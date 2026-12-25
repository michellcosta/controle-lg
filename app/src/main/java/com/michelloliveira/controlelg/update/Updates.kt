package com.michelloliveira.controlelg.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/**
 * Atualizações: o app não vem da Play Store, então consulta a última
 * release do repositório GitHub configurado (em Ajustes) e, se houver
 * código de versão maior, baixa e instala via PackageInstaller.
 *
 * Formato da tag da release: vX.Y.Z — o código (X*10000+Y*100+Z) é comparado
 * com o versionCode instalado; anexe o `controle-lg-X.Y.Z.apk` como asset.
 */
object Updates {

    private const val TAG = "Updates"

    /** [sha256]: hex minúsculo vindo do campo "digest" do asset na API do GitHub */
    class Release(val version: String, val code: Long, val apkUrl: String, val sha256: String)

    data class State(
        val checking: Boolean = false,
        /** -1 = nada; 0..100 = baixando (%); 101 = aguardando confirmação do Android */
        val progress: Int = -1,
        val available: Release? = null,
        val message: String? = null,
        val error: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun update(transform: (State) -> State) {
        _state.value = transform(_state.value)
    }

    fun installedCode(ctx: Context): Long = try {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
    } catch (_: Exception) {
        0L
    }

    fun installedName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    } catch (_: Exception) {
        ""
    }

    /** Consulta a última release do GitHub. Lança exceção em falha de rede. */
    suspend fun check(ctx: Context, http: OkHttpClient, repo: String?): Release? {
        if (repo.isNullOrBlank() || !repo.contains("/")) {
            throw IOException("Configure o repositório (dono/repo) primeiro")
        }
        update { it.copy(checking = true, error = null, message = null) }
        try {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ControleLG")
                .build()
            val o = withContext(Dispatchers.IO) {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    JSONObject(resp.body?.string() ?: "{}")
                }
            }
            val release = parse(o) ?: throw IOException("Release sem APK anexado")
            val newer = release.takeIf { it.code > installedCode(ctx) }
            update { it.copy(checking = false, available = newer) }
            return newer
        } catch (e: Exception) {
            update { it.copy(checking = false, error = e.message ?: "falha ao verificar") }
            throw e
        }
    }

    /**
     * Baixa a nova versão e entrega ao instalador do Android, que pede a
     * confirmação do usuário (resultado chega no InstallReceiver).
     */
    fun install(ctx: Context, http: OkHttpClient) {
        val release = _state.value.available ?: return
        val current = _state.value.progress
        if (current in 0..100) return // já baixando
        update { it.copy(progress = 0, error = null, message = null) }
        scope.launch {
            val installer = ctx.packageManager.packageInstaller
            var id = -1
            try {
                val req = Request.Builder().url(release.apkUrl)
                    .header("User-Agent", "ControleLG").build()
                val params = PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL,
                )
                params.setAppPackageName(ctx.packageName)
                // Android 12+: quando este app já é o instalador do próprio app, a
                // atualização é feita sem a janela "Quer atualizar este app?".
                if (Build.VERSION.SDK_INT >= 31) {
                    params.setRequireUserAction(
                        PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED,
                    )
                }
                id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    withContext(Dispatchers.IO) {
                        http.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                            val body = resp.body ?: throw IOException("resposta vazia")
                            val total = body.contentLength()
                            val digest = java.security.MessageDigest.getInstance("SHA-256")
                            session.openWrite("controlelg.apk", 0, total).use { out ->
                                body.byteStream().use { input ->
                                    val buf = ByteArray(64 * 1024)
                                    var done = 0L
                                    while (true) {
                                        val n = input.read(buf)
                                        if (n < 0) break
                                        out.write(buf, 0, n)
                                        digest.update(buf, 0, n)
                                        done += n
                                        if (total > 0) {
                                            update {
                                                it.copy(
                                                    progress = (done * 100 / total)
                                                        .toInt()
                                                        .coerceIn(0, 100),
                                                )
                                            }
                                        }
                                    }
                                }
                                session.fsync(out)
                            }
                            val got = digest.digest().joinToString("") { "%02x".format(it) }
                            if (got != release.sha256) {
                                throw IOException("hash do APK não confere — download descartado")
                            }
                        }
                    }
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    val result = PendingIntent.getBroadcast(
                        ctx, id, Intent(ctx, InstallReceiver::class.java), flags,
                    )
                    update { it.copy(progress = 101) }
                    session.commit(result.intentSender)
                }
            } catch (e: Exception) {
                if (id >= 0) {
                    try {
                        installer.abandonSession(id)
                    } catch (_: Exception) {
                        // sessão já fechada
                    }
                }
                failed("Falha na atualização: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    /** A instalação terminou com sucesso (o processo é reiniciado pelo Android). */
    fun installed() {
        update { State(available = _state.value.available) }
    }

    /** A instalação falhou ou foi cancelada pelo usuário. */
    fun failed(message: String) {
        Log.w(TAG, "install: $message")
        update { State(available = _state.value.available, error = message) }
    }

    /** Lê a release: versão da tag (vX.Y.Z), código (X*10000+Y*100+Z) e o .apk anexado. */
    private fun parse(o: JSONObject): Release? {
        val tag = o.optString("tag_name")
        val version = tag.removePrefix("v")
        val code = tagCode(tag) ?: return null
        var url: String? = null
        var sha: String? = null
        val assets = o.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                    url = a.optString("browser_download_url")
                    // GitHub expõe "digest": "sha256:<hex>" em cada asset
                    sha = a.optString("digest")
                        .removePrefix("sha256:")
                        .lowercase()
                        .takeIf { Regex("[0-9a-f]{64}").matches(it) }
                    break
                }
            }
        }
        // sem asset .apk NÃO instala: cair para html_url baixaria uma página HTML
        url ?: return null
        // sem hash publicado não há como verificar a integridade: não oferece
        sha ?: throw IOException("Release sem hash SHA-256 do APK — não é seguro instalar")
        return Release(version, code, url, sha)
    }

    /**
     * vX.Y.Z → X*10000 + Y*100 + Z. O esquema antigo usava só o último número
     * (v1.1.0 virava código 0 e nunca atualizava); este compara qualquer
     * versão nova com a instalada.
     */
    private fun tagCode(tag: String): Long? {
        val p = tag.removePrefix("v").split('.')
        val major = p.getOrNull(0)?.toLongOrNull() ?: return null
        val minor = p.getOrNull(1)?.toLongOrNull() ?: 0L
        val patch = p.getOrNull(2)?.toLongOrNull() ?: 0L
        return major * 10_000 + minor * 100 + patch
    }
}
