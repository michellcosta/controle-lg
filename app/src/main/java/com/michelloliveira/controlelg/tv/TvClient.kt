package com.michelloliveira.controlelg.tv

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import com.michelloliveira.controlelg.BuildConfig
import com.michelloliveira.controlelg.data.TvRepository

/** Estado da conexão com a TV */
sealed interface TvConnectionState {
    data object Disconnected : TvConnectionState
    data object Connecting : TvConnectionState
    /** Diálogo "Sim/Não" aberto na TV (modo antigo PROMPT) */
    data object WaitingPairing : TvConnectionState
    /** TV mostrou o código numérico — usuário digita no celular */
    data object WaitingPin : TvConnectionState
    data object Connected : TvConnectionState
    data class Failed(val message: String) : TvConnectionState
}

data class VolumeState(val volume: Int, val muted: Boolean)

data class TvApp(val id: String, val title: String, val icon: String?)

data class TvChannel(val channelId: String, val number: String?, val name: String?)

/**
 * Cliente do protocolo SSAP do webOS: um WebSocket principal (wss:3001 com
 * fallback ws:3000), registro/pareamento com client-key, comandos, inscrições
 * (volume, app em foco) e keepalive por ping a cada 10s.
 */
class TvClient(private val context: Context, private val repo: TvRepository) {

    init {
        RedeLocal.iniciar(context)
    }

    /** presa ao Wi-Fi: a TV não é alcançável pela VPN nem pelos dados móveis */
    private val http: OkHttpClient =
        TvNetwork.client.newBuilder().socketFactory(RedeLocal.fabrica).build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val counter = AtomicInteger(0)
    private val pending = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val subscriptions = ConcurrentHashMap<String, (JSONObject) -> Unit>()

    @Volatile private var ws: WebSocket? = null
    @Volatile private var manualClose = false
    @Volatile private var registered = CompletableDeferred<Boolean>()
    private var reconnectJob: kotlinx.coroutines.Job? = null

    /** identifica a sessão atual: callbacks de sockets velhos são ignorados */
    @Volatile private var sessionId = 0

    /**
     * Muda a cada disconnect() (trocar de TV, cancelar). Uma conexão que
     * começou antes disso desiste: sem isso ela seguia para a TV antiga já
     * com a chave da nova, e misturava os pareamentos.
     */
    private val pedido = AtomicInteger(0)

    /** socket ainda abrindo — disconnect() o derruba sem esperar o timeout */
    @Volatile private var abrindo: WebSocket? = null

    /** serializa as conexões — init, powerOn, resume e reconexão não correm em paralelo */
    private val connectMutex = Mutex()

    /** ciclos extras de auto-retry após falha de conexão (evita loop infinito) */
    private var autoRetryCycles = 0
    private var currentIp: String? = null

    /**
     * TVs mais novas rejeitam o manifest assinado antigo ("blacklisted
     * certificate") — quando isso acontece, trocamos para o manifest sem
     * assinatura e lembramos da preferência para as próximas conexões.
     */
    private var preferUnsigned = false

    /** sinaliza para connect() repetir o registro sem assinatura */
    private var retryUnsignedRequested = false

    /** TV não suportou pareamento PIN: repetir com PROMPT (aceitar na TV) */
    private var fallbackPromptRequested = false

    /** último erro do registro, para exibir na mensagem de falha */
    private var lastRegisterError: String? = null

    /** erro do último código digitado (ex.: código errado) — exibido na UI */
    val pinError = MutableStateFlow<String?>(null)

    private var pendingPinId: String? = null

    val state = MutableStateFlow<TvConnectionState>(TvConnectionState.Disconnected)
    val volume = MutableStateFlow(VolumeState(0, false))
    val foregroundApp = MutableStateFlow<String?>(null)

    val pointer = PointerClient(http)
    private var pointerPath: String? = null

    // ---------------------------------------------------------------- conexão

    suspend fun connect(ip: String) {
        val meu = pedido.get()
        connectMutex.withLock {
            if (meu == pedido.get()) conectar(ip, meu)
        }
    }

    /** A conexão foi cancelada no meio: não deixa "Conectando…" preso na tela. */
    private fun desistir() {
        if (state.value is TvConnectionState.Connecting) state.value = TvConnectionState.Disconnected
    }

    private suspend fun conectar(ip: String, meu: Int) {
        // NÃO cancela reconnectJob aqui: o próprio job de reconexão chama
        // connect() — cancelá-lo mataria a tentativa em andamento (bug do
        // "conectando... e não volta"). Quem cancela é scheduleReconnect().
        manualClose = false
        // a preferência de manifest é da TV anterior, não desta
        if (ip != currentIp) preferUnsigned = false
        currentIp = ip
        // descarta socket velho/zumbi de uma sessão anterior
        ws?.cancel()
        ws = null

        var tryUnsignedNow = preferUnsigned
        // sem chave salva: tenta pareamento por CÓDIGO (PIN, sem "Sim" na TV);
        // se a TV não suportar, cai para o PROMPT (aceitar na tela)
        var tryPin = repo.clientKey.isNullOrEmpty()
        while (true) {
            val registro = CompletableDeferred<Boolean>()
            registered = registro
            retryUnsignedRequested = false
            fallbackPromptRequested = false
            lastRegisterError = null
            pinError.value = null
            manualClose = false
            state.value = TvConnectionState.Connecting
            Log.i(TAG, "conectando a $ip (tls=${repo.useTls}, unsigned=$tryUnsignedNow, pin=$tryPin)")

            // TV 2023+ aceita só wss:3001; antigas só ws:3000. Tenta na ordem,
            // lembrando qual funcionou da última vez para acelerar reconexão.
            val preferred = if (repo.useTls) 0 else 1
            val urls = listOf(
                if (preferred == 0) "wss://$ip:3001" else "ws://$ip:3000",
                if (preferred == 0) "ws://$ip:3000" else "wss://$ip:3001",
            )
            var opened: WebSocket? = null
            val session = ++sessionId
            for (url in urls) {
                val deferred = CompletableDeferred<Boolean>()
                val socket = http.newWebSocket(
                    Request.Builder().url(url).build(),
                    sessionListener(deferred, session, meu),
                )
                abrindo = socket
                if (meu != pedido.get()) socket.cancel()
                val ok = try {
                    withTimeoutOrNull(6000) { deferred.await() } ?: false
                } finally {
                    abrindo = null
                }
                if (meu != pedido.get()) {
                    socket.cancel()
                    desistir()
                    return
                }
                if (ok) {
                    opened = socket
                    repo.useTls = url.startsWith("wss")
                    break
                } else {
                    socket.cancel()
                }
            }

            if (opened == null) {
                // se o powerOn cancelou (disconnect) durante esta tentativa,
                // respeita: não sobrescreve o estado "TV desligada" com Failed
                if (manualClose) return
                if (repo.isPaired) {
                    // TV já pareada que não responde = está desligada/dormindo.
                    // Sem tela de erro: volta para "TV desligada" com o Ligar.
                    state.value = TvConnectionState.Disconnected
                    return
                }
                state.value = TvConnectionState.Failed(
                    "TV não respondeu em $ip (portas 3001/3000). Verifique se a TV está ligada e na mesma Wi-Fi."
                )
                // às vezes a TV engasga logo depois do app voltar do segundo
                // plano: tenta de novo sozinho, com limite de ciclos
                if (autoRetryCycles < 2) {
                    autoRetryCycles++
                    scheduleReconnect()
                }
                return
            }
            ws = opened
            if (meu != pedido.get()) {
                opened.cancel()
                ws = null
                desistir()
                return
            }
            // modo PIN só quando não há chave salva (com chave, o registro é silencioso)
            sendRegister(
                pairingMode = if (repo.clientKey.isNullOrEmpty() && tryPin) "PIN" else "PROMPT"
            )
            val paired = withTimeoutOrNull(PAIRING_TIMEOUT_MS) { registro.await() } ?: false
            if (meu != pedido.get()) {
                desistir()
                return
            }
            if (manualClose) return // desconectaram no meio do pareamento
            if (paired) return // Connected já foi definido pelo onRegistered

            when {
                // TV recusou o certificado assinado: reconecta com manifest sem assinatura
                retryUnsignedRequested && !tryUnsignedNow -> {
                    tryUnsignedNow = true
                    preferUnsigned = true
                    closeSocket(cancelarReconexao = false)
                }

                // TV não suportou pareamento PIN: repete com PROMPT
                fallbackPromptRequested && tryPin -> {
                    Log.w(TAG, "PIN não suportado/aceito — caindo para PROMPT")
                    tryPin = false
                    closeSocket(cancelarReconexao = false)
                }

                state.value is TvConnectionState.WaitingPin -> {
                    state.value = TvConnectionState.Failed(
                        "Tempo esgotado: digite o código exibido na TV e tente novamente."
                    )
                    closeSocket()
                    return
                }

                state.value is TvConnectionState.WaitingPairing -> {
                    state.value = TvConnectionState.Failed(
                        "Tempo esgotado: aceite o pareamento na tela da TV e tente novamente."
                    )
                    closeSocket()
                    return
                }

                else -> {
                    val detail = lastRegisterError
                    if (detail != null) {
                        state.value = TvConnectionState.Failed(
                            "Pareamento recusado pela TV ($detail).\n\n" +
                                "Se persistir: reinicie a TV e, em Ajustes dela, verifique a opção " +
                                "“LG Connect Apps” (Conexão de apps móveis)."
                        )
                    } else if (state.value is TvConnectionState.Connecting) {
                        state.value =
                            TvConnectionState.Failed("A TV fechou a conexão durante o registro.")
                    }
                    closeSocket()
                    return
                }
            }
        }
    }

    /** Reconexão automática com sonda: só dispara o connect se a TV
     *  responder na rede (sem martelar contra TV desligada) */
    fun scheduleReconnect() {
        if (manualClose) return
        val ip = repo.tvIp ?: return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            var wait = 2000L
            repeat(4) {
                delay(wait)
                if (state.value == TvConnectionState.Connected) return@launch
                if (probeAlive(ip)) {
                    connect(ip)
                    if (state.value == TvConnectionState.Connected) return@launch
                }
                wait = (wait * 2).coerceAtMost(20000L)
            }
        }
    }

    fun disconnect() {
        pedido.incrementAndGet()
        abrindo?.cancel()
        closeSocket()
        state.value = TvConnectionState.Disconnected
    }

    /**
     * Fecha tudo sem alterar o estado visível. As novas tentativas dentro de
     * conectar() mantêm a reconexão: pode ser ela mesma quem está rodando.
     */
    private fun closeSocket(cancelarReconexao: Boolean = true) {
        manualClose = true
        if (cancelarReconexao) reconnectJob?.cancel()
        ws?.close(1000, "bye")
        ws = null
        pointer.close()
        pointerPath = null
        failPending()
        registered.complete(false) // acorda connect() esperando o pareamento
        registered = CompletableDeferred()
    }

    /** Libera chamadas/inscrições pendentes quando o socket cai (sem esperar timeout) */
    private fun failPending() {
        pending.values.forEach { it.cancel() }
        pending.clear()
        subscriptions.clear()
    }

    /**
     * Único listener da sessão: sinaliza o handshake via deferred e,
     * depois, processa todas as mensagens SSAP do socket.
     */
    private fun sessionListener(deferred: CompletableDeferred<Boolean>, session: Int, meu: Int) =
        object : WebSocketListener() {
            /** mensagem atrasada da TV anterior não pode gravar nada na atual */
            private fun vale() = session == sessionId && meu == pedido.get()

            override fun onOpen(webSocket: WebSocket, response: Response) {
                deferred.complete(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!vale()) return
                // só em debug: a mensagem "registered" carrega a client-key
                if (BuildConfig.DEBUG) Log.d(TAG, "recv ${text.take(200)}")
                val obj = try {
                    JSONObject(text)
                } catch (_: Exception) {
                    return
                }
                handleMessage(obj)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "socket falhou: ${t.message}")
                deferred.complete(false)
                if (vale()) onSocketDead()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.i(TAG, "socket fechado pela TV (code=$code, $reason)")
                if (vale()) onSocketDead()
            }
        }

    private fun onSocketDead() {
        if (ws == null || manualClose) return
        ws = null
        pointer.close()
        pointerPath = null
        failPending()
        registered.complete(false)
        if (state.value != TvConnectionState.Disconnected) {
            state.value = TvConnectionState.Disconnected
        }
        // reconexão com sonda: no máximo 3 tentativas, cada uma só dispara
        // o connect se a TV responder na rede (sem tempestade contra TV desligada)
        scheduleReconnect()
    }

    /**
     * Garante que a conexão está viva e válida — chamado ao voltar para o app.
     * - "Conectado" mas socket morto (app congelado em segundo plano): valida
     *   com um ping SSAP curto e reconecta se não responder
     * - Desconectado e TV viva na rede: reconecta
     */
    suspend fun ensureAlive() {
        val ip = repo.tvIp ?: return
        when (state.value) {
            is TvConnectionState.Connected -> {
                val vivo = withTimeoutOrNull(2500) {
                    call("ssap://system/ping") != null
                } ?: false
                if (!vivo) {
                    Log.w(TAG, "conexão zumbi detectada — reconectando")
                    onSocketDeadInternal()
                    if (probeAlive(ip)) connect(ip)
                }
            }
            is TvConnectionState.Disconnected, is TvConnectionState.Failed -> {
                if (probeAlive(ip)) connect(ip)
            }
            else -> {}
        }
    }

    /** Derruba sem mudar o estado visível (uso interno da recuperação) */
    private fun onSocketDeadInternal() {
        manualClose = true
        reconnectJob?.cancel()
        ws?.cancel()
        ws = null
        pointer.close()
        pointerPath = null
        failPending()
        registered.complete(false)
        registered = CompletableDeferred()
    }

    private suspend fun sendRegister(pairingMode: String) {
        val payload = loadPairingPayload(unsigned = preferUnsigned)
        payload.put("pairingType", pairingMode)
        Log.i(
            TAG,
            "enviando register (modo=$pairingMode, unsigned=$preferUnsigned, com-key=${repo.clientKey != null})"
        )
        val msg = JSONObject()
            .put("type", "register")
            .put("id", ID_REGISTER)
            .put("payload", payload)
        ws?.send(msg.toString())
    }

    /**
     * Payload de registro: pairing.json (asset lgtv2) + client-key salva.
     * Com unsigned=true, remove as assinaturas, mescla as permissões "signed"
     * nas permissões externas e volta appVersion para 1.0 (fallback oficial
     * para TVs que rejeitam o certificado antigo).
     */
    private fun loadPairingPayload(unsigned: Boolean): JSONObject {
        val payload = try {
            JSONObject(
                context.assets.open("pairing.json").bufferedReader().use { it.readText() }
            )
        } catch (_: Exception) {
            JSONObject()
                .put("forcePairing", false)
                .put("pairingType", "PROMPT")
                .put("manifest", JSONObject())
        }
        if (unsigned) {
            val manifest = payload.optJSONObject("manifest")
            if (manifest != null) {
                val merged = JSONArray()
                manifest.optJSONArray("permissions")?.let { arr ->
                    for (i in 0 until arr.length()) merged.put(arr.optString(i))
                }
                manifest.optJSONObject("signed")?.optJSONArray("permissions")?.let { arr ->
                    for (i in 0 until arr.length()) merged.put(arr.optString(i))
                }
                manifest.put("permissions", merged)
                manifest.remove("signatures")
                manifest.put("appVersion", "1.0")
                Log.i(TAG, "manifest sem assinatura: ${merged.length()} permissões")
            }
        }
        val key = repo.clientKey
        if (!key.isNullOrEmpty()) payload.put("client-key", key)
        return payload
    }

    private fun onRegistered(payload: JSONObject?) {
        autoRetryCycles = 0 // conectou: zera os ciclos de auto-retry
        val key = payload?.optString("client-key").orEmpty()
        if (key.isNotEmpty()) {
            repo.clientKey = key
            repo.isPaired = true
            Log.i(TAG, "client-key salva (len=${key.length})")
        }
        state.value = TvConnectionState.Connected
        registered.complete(true)

        val meu = pedido.get()
        scope.launch {
            fetchSystemInfo(meu)
            fetchMacAddresses(meu)
            if (meu != pedido.get()) return@launch
            subscribeVolume()
            subscribeForegroundApp()
            ensurePointerSocket()
        }
    }

    // ------------------------------------------------------------- pós-registro

    private suspend fun fetchSystemInfo(meu: Int) {
        val r = call("ssap://system/getSystemInfo") ?: return
        val model = r.optString("modelName").takeIf { it.isNotEmpty() }
            ?: r.optString("productName").takeIf { it.isNotEmpty() }
        if (!model.isNullOrEmpty() && meu == pedido.get()) repo.modelName = model
    }

    /** Coleta TODOS os campos "macAddress" da resposta (wifi, cabo, p2p) */
    private suspend fun fetchMacAddresses(meu: Int) {
        // o correto (mesmo do aiowebostv/HA) é "getinfo", todo minúsculo
        val uris = listOf(
            "ssap://com.webos.service.connectionmanager/getinfo",
            "ssap://com.webos.service.connectionmanager/getStatus",
            "ssap://system/network/info",
        )
        for (uri in uris) {
            val r = call(uri) ?: continue
            if (meu != pedido.get()) return
            val macs = collectMacsDeep(r)
                .filter { Regex("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}").matches(it) }
                .distinct()
            if (macs.isNotEmpty()) {
                Log.i(TAG, "MACs da TV capturados: $macs (via $uri)")
                repo.macAddresses = macs.toSet()
                return
            }
        }
        Log.w(TAG, "nenhum MAC obtido da TV — WOL pode não funcionar")
    }

    private fun collectMacsDeep(any: Any?): List<String> = when (any) {
        is JSONObject -> buildList {
            any.optString("macAddress").takeIf { it.isNotEmpty() }?.let { add(it) }
            any.keys().asSequence()
                .filter { it != "macAddress" }
                .forEach { addAll(collectMacsDeep(any.opt(it))) }
        }
        is JSONArray -> (0 until any.length()).flatMap { collectMacsDeep(any.opt(it)) }
        else -> emptyList()
    }

    private suspend fun subscribeVolume() {
        subscribe("ssap://audio/getVolume") { p ->
            // webOS novo manda tudo dentro de volumeStatus; o antigo, na raiz
            val vs = p.optJSONObject("volumeStatus")
            val atual = volume.value
            val v = when {
                p.has("volume") -> p.optInt("volume", atual.volume)
                vs != null && vs.has("volume") -> vs.optInt("volume", atual.volume)
                else -> atual.volume
            }
            val m = when {
                p.has("muted") -> p.optBoolean("muted", atual.muted)
                vs != null && vs.has("muteStatus") -> vs.optBoolean("muteStatus", atual.muted)
                vs != null && vs.has("mute") -> vs.optBoolean("mute", atual.muted)
                p.has("mute") -> p.optBoolean("mute", atual.muted)
                else -> atual.muted
            }
            volume.value = VolumeState(volume = v, muted = m)
        }
    }

    private suspend fun subscribeForegroundApp() {
        subscribe("ssap://com.webos.applicationManager/getForegroundAppInfo") { p ->
            foregroundApp.value = p.optString("appId").takeIf { it.isNotEmpty() }
        }
    }

    private suspend fun ensurePointerSocket(): Boolean {
        pointerPath?.let { if (pointer.isConnected()) return true }
        val r = call("ssap://com.webos.service.networkinput/getPointerInputSocket") ?: return false
        val path = r.optString("socketPath").takeIf { it.isNotEmpty() } ?: return false
        pointerPath = path
        return pointer.ensureConnected(path)
    }

    // ---------------------------------------------------------------- comandos

    /**
     * Requisição SSAP simples; devolve o payload ou null.
     * Timeout NÃO derruba o socket: uma chamada lenta (ex.: listLaunchPoints
     * em Wi-Fi fraca) não pode matar a conexão — socket morto é detectado
     * pelo ping do OkHttp (10s) e pelo ensureAlive() ao voltar pro app.
     */
    suspend fun call(
        uri: String,
        payload: JSONObject = JSONObject(),
        timeoutMs: Long = 10000,
    ): JSONObject? {
        val socket = ws ?: return null
        val id = "req-${counter.incrementAndGet()}"
        val deferred = CompletableDeferred<JSONObject>()
        pending[id] = deferred
        socket.send(requestMessage("request", uri, payload, id))
        return try {
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } catch (_: Exception) {
            null
        } finally {
            pending.remove(id)
        }
    }

    private suspend fun subscribe(uri: String, onEvent: (JSONObject) -> Unit) {
        val socket = ws ?: return
        val id = "sub-${counter.incrementAndGet()}"
        subscriptions[id] = onEvent
        socket.send(requestMessage("subscribe", uri, JSONObject(), id))
    }

    private fun requestMessage(type: String, uri: String, payload: JSONObject, id: String) =
        JSONObject()
            .put("type", type)
            .put("uri", uri)
            .put("payload", payload)
            .put("id", id)
            .toString()

    // ----------------------------------------------------------------- atalhos

    /**
     * Sonda leve: a TV responde na porta 3001/3000? (2s, sem abrir sessão)
     * Usada ao voltar para o app para não ficar girando spinner contra
     * uma TV desligada.
     */
    suspend fun probeAlive(ip: String): Boolean = withContext(Dispatchers.IO) {
        listOf(3001, 3000).any { port ->
            try {
                java.net.Socket().use { s ->
                    RedeLocal.prender(s)
                    s.connect(java.net.InetSocketAddress(ip, port), 2000)
                    true
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * Envia o código exibido na TV (pareamento PIN, 8 dígitos).
     * Em caso de código errado, o usuário pode tentar de novo — o erro
     * aparece em [pinError].
     */
    suspend fun submitPin(pin: String) {
        val socket = ws ?: return
        val id = "pin-${counter.incrementAndGet()}"
        pendingPinId = id
        socket.send(
            JSONObject()
                .put("type", "request")
                .put("uri", "ssap://pairing/setPin")
                .put("payload", JSONObject().put("pin", pin))
                .put("id", id)
                .toString()
        )
    }

    suspend fun button(name: String): Boolean {
        if (!ensurePointerSocket()) return false
        return pointer.button(name)
    }

    /**
     * Segura (ou solta) o clique do ponteiro, como o botão OK do Magic Remote.
     * É o que a TV entende como "pressionar e segurar" (ex.: editar apps na tela inicial).
     */
    suspend fun segurarOk(baixo: Boolean): Boolean {
        if (!ensurePointerSocket()) return false
        return pointer.move(0, 0, baixo)
    }

    suspend fun powerOff() {
        // TV vai derrubar o socket ao desligar: não reconectar automaticamente
        manualClose = true
        call("ssap://system/turnOff")
        ws?.close(1000, "off")
        ws = null
        pointer.close()
        pointerPath = null
        state.value = TvConnectionState.Disconnected
    }

    /**
     * Acende a tela: com Quick Start+ a TV aceita conexão em espera, mas o
     * painel só liga com este comando. Sem efeito se a rede da TV está morta.
     */
    suspend fun turnOn() {
        call("ssap://system/turnOn")
    }

    suspend fun volumeUp() = call("ssap://audio/volumeUp")
    suspend fun volumeDown() = call("ssap://audio/volumeDown")
    suspend fun setVolume(v: Int) = call("ssap://audio/setVolume", JSONObject().put("volume", v))
    suspend fun setMute(muted: Boolean) =
        call("ssap://audio/setMute", JSONObject().put("mute", muted))

    suspend fun channelUp() = call("ssap://tv/channelUp")
    suspend fun channelDown() = call("ssap://tv/channelDown")
    suspend fun openChannel(channelId: String) =
        call("ssap://tv/openChannel", JSONObject().put("channelId", channelId))

    suspend fun mediaPlay() = call("ssap://media.controls/play")
    suspend fun mediaPause() = call("ssap://media.controls/pause")
    suspend fun mediaStop() = call("ssap://media.controls/stop")
    suspend fun mediaRewind() = call("ssap://media.controls/rewind")
    suspend fun mediaForward() = call("ssap://media.controls/fastForward")

    suspend fun launchApp(appId: String) =
        call("ssap://com.webos.applicationManager/launch", JSONObject().put("id", appId))

    /** Lança um app com ordens em params (JSON) — usado pela integração Saimo. */
    suspend fun launchApp(appId: String, params: JSONObject?): JSONObject? {
        val payload = JSONObject().put("id", appId)
        if (params != null && params.length() > 0) payload.put("params", params)
        return call("ssap://com.webos.applicationManager/launch", payload)
    }

    /** Lança o Saimo TV com uma ordem (JSON em params do webOS). */
    suspend fun launchSaimo(params: JSONObject): JSONObject? =
        launchApp("com.nxconnect.tv", params)

    suspend fun listApps(): List<TvApp> {
        // listLaunchPoints pode ser lento em TV com muitos apps / Wi-Fi fraca
        val r = call(
            "ssap://com.webos.applicationManager/listLaunchPoints",
            timeoutMs = 30000,
        ) ?: return emptyList()
        val arr = r.optJSONArray("launchPoints") ?: return emptyList()
        val ip = repo.tvIp
        val apps = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            // diferentes firmwares guardam o ícone em campos diferentes
            val iconRaw = listOf("icon", "mediumLargeIcon", "largeIcon", "appIcon")
                .firstNotNullOfOrNull { field ->
                    o.optString(field).takeIf { it.isNotEmpty() }
                }
            // alguns firmwares devolvem 127.0.0.1 nos ícones — troca pelo IP real
            val icon = iconRaw
                ?.let { if (ip != null) it.replace("127.0.0.1", ip) else it }
                ?.let { raw ->
                    when {
                        raw.startsWith("http://") || raw.startsWith("https://") -> raw
                        ip == null -> null // sem IP conhecido não há URL montável
                        raw.startsWith("/") -> "http://$ip:3000$raw"
                        else -> "http://$ip:3000/$raw"
                    }
                }
            TvApp(
                id = id,
                title = o.optString("title").ifEmpty { id },
                icon = icon,
            )
        }
        // diagnóstico: mostra os primeiros ícones brutos e resolvidos
        if (arr.length() > 0) {
            val first = arr.optJSONObject(0)
            Log.i(TAG, "launchPoint[0] ícones brutos: icon=${first?.optString("icon")} " +
                "mediumLargeIcon=${first?.optString("mediumLargeIcon")} " +
                "largeIcon=${first?.optString("largeIcon")}")
            apps.take(3).forEach { Log.i(TAG, "app ${it.title}: icon=${it.icon}") }
        }
        return apps
    }

    suspend fun listChannels(): List<TvChannel> {
        val r = call("ssap://tv/getChannelList", timeoutMs = 30000) ?: return emptyList()
        val arr = r.optJSONArray("channelList") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("channelId").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            TvChannel(
                channelId = id,
                number = o.optString("channelNumber").takeIf { it.isNotEmpty() },
                name = o.optString("channelName").ifEmpty { null },
            )
        }
    }

    /** foco de campo de texto na TV (null = desconhecido) — via inscrição IME */
    val imeFocus = MutableStateFlow<Boolean?>(null)

    /**
     * Registra o teclado remoto no serviço IME da TV (subscribe). Alguns
     * firmwares só aceitam insertText depois deste registro; o mesmo canal
     * informa quando um campo de texto ganha/perde foco na TV.
     */
    suspend fun subscribeImeKeyboard() {
        subscribe("ssap://com.webos.service.ime/registerRemoteKeyboard") { p ->
            if (BuildConfig.DEBUG) Log.d(TAG, "IME: ${p.toString().take(160)}")
            if (p.has("focus")) imeFocus.value = p.optBoolean("focus")
        }
    }

    /** Digita texto no campo em foco na TV */
    suspend fun insertText(text: String): JSONObject? {
        val r = call(
            "ssap://com.webos.service.ime/insertText",
            JSONObject().put("text", text).put("replace", 0),
        )
        if (r != null && !r.optBoolean("returnValue", true)) {
            Log.w(TAG, "insertText recusado: $r")
        }
        return r
    }

    suspend fun sendEnterKey() = call("ssap://com.webos.service.ime/sendEnterKey")

    suspend fun deleteCharacters(count: Int = 1) =
        call("ssap://com.webos.service.ime/deleteCharacters", JSONObject().put("count", count))

    // ----------------------------------------------------------------- interno

    private fun handleMessage(obj: JSONObject) {
        val type = obj.optString("type")
        val id = obj.optString("id")
        val payload = obj.optJSONObject("payload") ?: JSONObject()

        when (type) {
            "response", "push" -> {
                // resposta do registro: TV escolheu o modo de pareamento
                if (id == ID_REGISTER) {
                    when (payload.optString("pairingType")) {
                        "PIN" -> {
                            Log.i(TAG, "TV pediu código PIN — exibindo campo no celular")
                            state.value = TvConnectionState.WaitingPin
                            return
                        }
                        "PROMPT" -> {
                            if (state.value == TvConnectionState.WaitingPin) {
                                // raro: TV trocou o modo no meio — segue no PROMPT
                                state.value = TvConnectionState.WaitingPairing
                            } else if (state.value is TvConnectionState.Connecting) {
                                state.value = TvConnectionState.WaitingPairing
                            }
                            return
                        }
                    }
                }
                // resposta do setPin (código digitado)
                if (id == pendingPinId) {
                    pendingPinId = null
                    if (payload.optBoolean("returnValue", true)) {
                        Log.i(TAG, "PIN aceito, aguardando registered")
                    } else {
                        Log.w(TAG, "PIN recusado: $payload")
                        pinError.value = "Código incorreto ou expirado. Veja o número na TV."
                    }
                    return
                }
                if (id == ID_REGISTER && payload.optBoolean("returnValue", false)) {
                    // registro aceito sem client-key novo? (raro) — considera pronto
                    if (!registered.isCompleted) onRegistered(payload)
                    return
                }
                subscriptions[id]?.invoke(payload)
                pending[id]?.complete(payload)
            }

            "registered" -> {
                Log.i(TAG, "pareamento aceito pela TV")
                onRegistered(payload)
            }

            "error" -> {
                val errorCode = payload.optString("errorCode")
                val errorText = payload.optString("errorText")
                if (errorCode.isNotEmpty() || errorText.isNotEmpty()) {
                    Log.w(TAG, "erro da TV: id=$id code=$errorCode text=$errorText")
                }
                // erro no setPin: mantém a tela do código e mostra o erro
                if (id == pendingPinId) {
                    pendingPinId = null
                    pinError.value = "Código incorreto ou expirado. Veja o número na TV."
                    return
                }
                if (id == ID_REGISTER && !registered.isCompleted) {
                    val motivo = listOf(errorText, errorCode)
                        .filter { it.isNotEmpty() }
                        .joinToString(" · ")
                        .ifEmpty { "erro desconhecido" }
                    if (state.value == TvConnectionState.WaitingPin) {
                        // PIN não aceito por essa TV: repete com PROMPT
                        Log.w(TAG, "PIN falhou ($motivo) — caindo para PROMPT")
                        fallbackPromptRequested = true
                        registered.complete(false)
                        return
                    }
                    if (!preferUnsigned) {
                        // primeira recusa: reconecta e repete sem assinatura
                        Log.w(TAG, "registro recusado com manifest assinado — repetindo sem assinatura")
                        lastRegisterError = motivo
                        retryUnsignedRequested = true
                        registered.complete(false)
                        return
                    }
                    Log.w(TAG, "registro recusado também sem assinatura: $motivo")
                    lastRegisterError = motivo
                    registered.complete(false)
                    return
                }
                pending.remove(id)?.complete(payload)
            }
        }
    }

    private companion object {
        private const val TAG = "TvClient"
        const val ID_REGISTER = "register_0"
        const val PAIRING_TIMEOUT_MS = 130_000L
    }
}
