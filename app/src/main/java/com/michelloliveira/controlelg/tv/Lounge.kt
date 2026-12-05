package com.michelloliveira.controlelg.tv

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.Reader
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Cliente da YouTube Lounge API — o protocolo por trás do "Vincular com
 * código da TV". Pareia com o código de 12 dígitos, abre uma sessão na TV
 * e envia comandos (tocar vídeo/fila) que chegam ao app do YouTube da TV,
 * sem passar pelo teclado virtual.
 *
 * Porta do protocolo conforme implementações de referência abertas
 * (pairing/get_screen, bc/bind, handleCommand com setPlaylist).
 */
object Lounge {

    private const val TAG = "Lounge"
    const val BASE = "https://www.youtube.com/api/lounge"

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private fun Request.Builder.yt(): Request.Builder =
        header("User-Agent", UA).header("Origin", "https://www.youtube.com")

    /** TV pareada ("screen" na Lounge API) */
    data class Screen(
        val screenId: String,
        var loungeToken: String,
        val name: String,
        var expiration: Long,
    )

    class PairingException(message: String) : Exception(message)
    private class AuthException : Exception("token recusado")

    /** Pareia com o código de 12 dígitos exibido no YouTube da TV. */
    fun pairWithCode(http: OkHttpClient, code: String): Screen {
        val digits = code.filter { it.isDigit() }
        if (digits.length < 6) throw PairingException("Código inválido (são 12 dígitos)")
        val req = Request.Builder()
            .url("$BASE/pairing/get_screen")
            .yt()
            .post(FormBody.Builder().add("pairing_code", digits).build())
            .build()
        return http.newCall(req).execute().use { resp ->
            val text = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                throw PairingException(
                    if (resp.code == 404) "Código não encontrado — gere um novo no YouTube da TV"
                    else "Falha ao parear (HTTP ${resp.code})"
                )
            }
            val screen = try {
                JSONObject(text).optJSONObject("screen")
            } catch (_: Exception) {
                null
            } ?: throw PairingException("Resposta inesperada do YouTube")
            val id = screen.optString("screenId")
            val token = screen.optString("loungeToken")
            if (id.isEmpty() || token.isEmpty()) throw PairingException("Resposta incompleta do YouTube")
            Screen(
                screenId = id,
                loungeToken = token,
                name = screen.optString("name").ifEmpty { "TV" },
                expiration = normExpiration(screen.optLong("expiration", 0L)),
            )
        }
    }

    private fun normExpiration(value: Long): Long {
        val now = System.currentTimeMillis()
        return if (value > now) value else now + 3L * 24 * 3600 * 1000
    }

    /**
     * Sessão viva com a TV: renova token, abre a sessão (bind), escuta
     * eventos em long-poll e envia comandos em ordem.
     */
    class Session(
        private val deviceId: String,
        private val deviceName: String,
    ) {
        private val http = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        private val pollHttp = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS) // long-poll fica aberto
            .build()

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var screen: Screen? = null
        private var job: Job? = null
        private var sid: String? = null
        private var gsessionId: String? = null
    private var lastEventId = 0
    private val rid = AtomicInteger(1)
    private val ofs = AtomicInteger(0)
    private val gen = AtomicInteger(0)

    /** long-poll em andamento — cancelado no stop() para não ficar pendurado */
    @Volatile private var pollCall: okhttp3.Call? = null

    /** token recusado N vezes seguidas = TV desvinculada */
    private var authFails = 0

    /** true quando a TV foi desvinculada (loop parou de tentar) */
    val unlinked = MutableStateFlow(false)

    /** timestamp do último loungeStatus recebido (confirmação da TV) */
    @Volatile var lastLoungeStatusMs: Long = 0
        private set

    val connected = MutableStateFlow(false)

    fun start(target: Screen) {
        screen = target
        unlinked.value = false
        authFails = 0
        job?.cancel()
        job = scope.launch { loop() }
    }

    fun stop() {
        gen.incrementAndGet() // invalida loops/polls em andamento
        job?.cancel()
        pollCall?.cancel() // long-poll aberto não pode ficar pendurado
        pollCall = null
        sid = null
        gsessionId = null
        connected.value = false
    }

    fun command(name: String, params: Map<String, String> = emptyMap()) {
        scope.launch { sendCommand(name, params, allowRetry = true) }
    }

        private fun alive(g: Int): Boolean = gen.get() == g

        private suspend fun loop() {
            val g = gen.incrementAndGet()
            var backoff = 1500L
            while (true) {
                val target = screen ?: return
                try {
                    if (!connected.value || System.currentTimeMillis() > target.expiration - 3_600_000L) {
                        refresh(target)
                    }
                    bind(target, g)
                    connected.value = true
                    authFails = 0
                    backoff = 1500L
                    longPoll(target, g)
                    sid = null
                    connected.value = false
                } catch (_: AuthException) {
                    connected.value = false
                    authFails++
                    // token recusado repetidas vezes = TV desvinculada:
                    // para o loop em vez de tentar para sempre
                    if (authFails >= 3) {
                        Log.w(TAG, "token recusado $authFails vezes — TV desvinculada")
                        unlinked.value = true
                        return
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "sessão: ${e.javaClass.simpleName} ${e.message}")
                    sid = null
                    connected.value = false
                }
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(15_000L)
            }
        }

        private suspend fun refresh(target: Screen) {
            val req = Request.Builder()
                .url("$BASE/pairing/get_lounge_token_batch")
                .yt()
                .post(FormBody.Builder().add("screen_ids", target.screenId).build())
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string() ?: ""
                if (!resp.isSuccessful) throw IOException("token: HTTP ${resp.code}")
                val screen = JSONObject(text).optJSONArray("screens")?.optJSONObject(0)
                    ?: throw IOException("token: TV desconhecida")
                target.loungeToken = screen.optString("loungeToken")
                target.expiration = normExpiration(screen.optLong("expiration", 0L))
            }
        }

        private suspend fun bind(target: Screen, g: Int) {
            sid = null
            gsessionId = null
            lastEventId = 0
            rid.set(1)
            ofs.set(0) // sessão nova: sequência de comandos recomeça do zero
            val url = "$BASE/bc/bind?RID=${rid.getAndIncrement()}&VER=8&CVER=1&auth_failure_option=send_error"
            val form = FormBody.Builder()
                .add("app", "web")
                .add("mdx-version", "3")
                .add("name", deviceName)
                .add("id", deviceId)
                .add("device", "REMOTE_CONTROL")
                .add("capabilities", "que,dsdtr,atp")
                .add("method", "setPlaylist")
                .add("magnaKey", "cloudPairedDevice")
                .add("ui", "false")
                .add("deviceContext", "user_agent=dunno&window_width_points=&window_height_points=&os_name=android&ms=")
                .add("theme", "cl")
                .add("loungeIdToken", target.loungeToken)
                .build()
            val req = Request.Builder().url(url).yt().post(form).build()
            withContext(Dispatchers.IO) {
                http.newCall(req).execute().use { resp ->
                    if (resp.code == 401 || resp.code == 403) throw AuthException()
                    if (!resp.isSuccessful) throw IOException("bind: HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("bind: resposta vazia")
                    parseChunks(body.charStream(), { sid != null && gsessionId != null }) { event ->
                        if (alive(g)) handle(event)
                    }
                }
            }
            if (sid == null || gsessionId == null) throw IOException("bind: sem ID de sessão")
        }

        private suspend fun longPoll(target: Screen, g: Int) {
            val s = sid ?: return
            val gs = gsessionId ?: return
            val url =
                "$BASE/bc/bind".toHttpUrl().newBuilder()
                    .addQueryParameter("name", deviceName)
                    .addQueryParameter("loungeIdToken", target.loungeToken)
                    .addQueryParameter("SID", s)
                    .addQueryParameter("AID", lastEventId.toString())
                    .addQueryParameter("gsessionid", gs)
                    .addQueryParameter("device", "REMOTE_CONTROL")
                    .addQueryParameter("app", "youtube-desktop")
                    .addQueryParameter("VER", "8")
                    .addQueryParameter("v", "2")
                    .addQueryParameter("RID", "rpc")
                    .addQueryParameter("CI", "0")
                    .addQueryParameter("TYPE", "xmlhttp")
                    .build()
            val call = pollHttp.newCall(Request.Builder().url(url).yt().get().build())
            pollCall = call
            try {
                call.execute().use { resp ->
                    when (resp.code) {
                        200 -> {}
                        401, 403 -> throw AuthException()
                        400, 404, 410 -> {
                            sid = null // sessão expirada: o loop reabre
                            return
                        }
                        else -> throw IOException("listen: HTTP ${resp.code}")
                    }
                    val body = resp.body ?: return
                    parseChunks(body.charStream(), { false }) { event ->
                        if (alive(g)) handle(event)
                    }
                }
            } catch (_: SocketTimeoutException) {
                // nada recebido por um tempo: escuta de novo
            } finally {
                if (pollCall === call) pollCall = null
            }
        }

        private fun handle(event: JSONArray) {
            val id = event.optInt(0, -1)
            if (id > lastEventId) lastEventId = id
            val payload = event.optJSONArray(1) ?: return
            when (val name = payload.optString(0)) {
                "c" -> sid = payload.optString(1).ifEmpty { null }
                "S" -> gsessionId = payload.optString(1).ifEmpty { null }
                "loungeStatus" -> lastLoungeStatusMs = System.currentTimeMillis()
                else -> Log.d(TAG, "evento: $name")
            }
        }

        private suspend fun sendCommand(name: String, params: Map<String, String>, allowRetry: Boolean) {
            val target = screen ?: return
            // espera a sessão abrir (até 8s)
            val end = System.currentTimeMillis() + 8000
            while ((sid == null || gsessionId == null) && System.currentTimeMillis() < end) {
                delay(200)
            }
            val s = sid ?: return
            val gs = gsessionId ?: return
            val form = FormBody.Builder()
                .add("count", "1")
                .add("ofs", ofs.getAndIncrement().toString())
                .add("req0__sc", name)
            for ((k, v) in params) form.add("req0_$k", v)
            val url =
                "$BASE/bc/bind".toHttpUrl().newBuilder()
                    .addQueryParameter("name", deviceName)
                    .addQueryParameter("loungeIdToken", target.loungeToken)
                    .addQueryParameter("SID", s)
                    .addQueryParameter("AID", lastEventId.toString())
                    .addQueryParameter("gsessionid", gs)
                    .addQueryParameter("VER", "8")
                    .addQueryParameter("v", "2")
                    .addQueryParameter("RID", rid.getAndIncrement().toString())
                    .build()
            var retry = false
            try {
                withContext(Dispatchers.IO) {
                    http.newCall(Request.Builder().url(url).yt().post(form.build()).build())
                        .execute()
                        .use { resp ->
                            if (!resp.isSuccessful) {
                                if (resp.code in 400..410) {
                                    sid = null // sessão velha: reabre e tenta 1x
                                    retry = true
                                }
                            }
                        }
                }
            } catch (_: Exception) {
            }
            if (retry && allowRetry) sendCommand(name, params, false)
        }

        /** Lê o formato "BrowserChannel": tamanho + array JSON de eventos. */
        private suspend fun parseChunks(
            reader: Reader,
            shouldStop: () -> Boolean,
            onEvent: (JSONArray) -> Unit,
        ) = withContext(Dispatchers.IO) {
            val br = BufferedReader(reader)
            val buf = StringBuilder()
            var inChunk = false
            while (true) {
                val line = br.readLine() ?: break
                if (!inChunk) {
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith(")]}'")) continue
                    inChunk = true
                    buf.setLength(0)
                    if (trimmed.all { it.isDigit() }) continue
                }
                buf.append(line).append('\n')
                val text = buf.toString().trim()
                if (text.startsWith("[") && text.endsWith("]")) {
                    val arr = try {
                        JSONArray(text)
                    } catch (_: Exception) {
                        null
                    }
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            arr.optJSONArray(i)?.let(onEvent)
                        }
                        inChunk = false
                        buf.setLength(0)
                        if (shouldStop()) return@withContext
                    }
                }
                if (buf.length > 4_000_000) {
                    inChunk = false
                    buf.setLength(0)
                }
            }
        }

        suspend fun waitConnected(timeoutMs: Long = 8000): Boolean =
            withTimeoutOrNull(timeoutMs) {
                while (!connected.value) delay(200)
                true
            } ?: false
    }
}
