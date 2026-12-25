package com.michelloliveira.controlelg.data

import android.content.Context
import com.michelloliveira.controlelg.tv.DiscoveredTv
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Persistência simples: IP/porta da TV, chave de pareamento, MAC para WOL,
 * preferências de UI e a integração do YouTube Lounge.
 */
class TvRepository(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences("controle_lg", Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- TV

    var tvIp: String?
        get() = prefs.getString(KEY_IP, null)
        set(v) = prefs.edit().putString(KEY_IP, v).apply()

    /** true = wss (porta 3001), false = ws (porta 3000) */
    var useTls: Boolean
        get() = prefs.getBoolean(KEY_TLS, true)
        set(v) = prefs.edit().putBoolean(KEY_TLS, v).apply()

    var clientKey: String?
        get() = prefs.getString(KEY_CLIENT_KEY, null)
        set(v) = prefs.edit().putString(KEY_CLIENT_KEY, v).apply()

    /** MACs da TV, aprendidos da própria TV no pareamento (Wi-Fi, cabo e P2P) */
    var macAddresses: Set<String>
        get() = prefs.getStringSet(KEY_MACS, emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet(KEY_MACS, v).apply()

    val primaryMac: String? get() = macAddresses.firstOrNull()

    var modelName: String?
        get() = prefs.getString(KEY_MODEL, null)
        set(v) = prefs.edit().putString(KEY_MODEL, v).apply()

    /** true depois que a TV já aceitou este celular (sem prompt de novo) */
    var isPaired: Boolean
        get() = prefs.getBoolean(KEY_PAIRED, false)
        set(v) = prefs.edit().putBoolean(KEY_PAIRED, v).apply()

    val hasSavedTv: Boolean get() = !tvIp.isNullOrEmpty()

    /** Esquece a TV inteira (IP, chave, MACs, modelo) */
    fun forgetTv() {
        prefs.edit()
            .remove(KEY_IP).remove(KEY_TLS)
            .remove(KEY_CLIENT_KEY).remove(KEY_PAIRED)
            .remove(KEY_MACS).remove(KEY_MODEL).remove(KEY_PERFIL_ATUAL)
            .apply()
    }

    // ------------------------------------------------------ TVs salvas (perfis)

    /** TV com apelido: identificada pelo uuid da TV (e o IP é só o último visto). */
    data class TvPerfil(
        val id: String,
        val nome: String,
        val ip: String,
        val uuid: String?,
        val macs: Set<String>,
        val clientKey: String?,
        val modelo: String?,
        val tls: Boolean,
        val ultimoUso: Long,
    )

    /** Perfil salvo desta TV achada na rede; null = TV nova. */
    fun perfilDa(tv: DiscoveredTv): TvPerfil? = perfis.firstOrNull { it.uuid != null && it.uuid == tv.uuid }
        ?: perfis.firstOrNull { it.ip == tv.ip && (it.uuid == null || tv.uuid == null) }

    var perfis: List<TvPerfil>
        get() {
            val bruto = prefs.getString(KEY_PERFIS, null) ?: return emptyList()
            return try {
                val arr = JSONArray(bruto)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val macs = o.optJSONArray("macs")?.let { m -> (0 until m.length()).map { m.optString(it) }.toSet() } ?: emptySet()
                    TvPerfil(
                        id = o.optString("id").ifEmpty { return@mapNotNull null },
                        nome = o.optString("nome"),
                        ip = o.optString("ip"),
                        uuid = o.optString("uuid").takeIf { it.isNotEmpty() },
                        macs = macs,
                        clientKey = o.optString("clientKey").takeIf { it.isNotEmpty() },
                        modelo = o.optString("modelo").takeIf { it.isNotEmpty() },
                        tls = o.optBoolean("tls", true),
                        ultimoUso = o.optLong("ultimoUso"),
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
        set(v) {
            val arr = JSONArray()
            v.forEach { p ->
                arr.put(
                    JSONObject()
                        .put("id", p.id).put("nome", p.nome).put("ip", p.ip)
                        .put("uuid", p.uuid ?: "").put("macs", JSONArray(p.macs.toList()))
                        .put("clientKey", p.clientKey ?: "").put("modelo", p.modelo ?: "")
                        .put("tls", p.tls).put("ultimoUso", p.ultimoUso),
                )
            }
            prefs.edit().putString(KEY_PERFIS, arr.toString()).apply()
        }

    /** Perfil em uso agora (os campos tvIp/clientKey/... acima são sempre os dele). */
    var perfilAtualId: String?
        get() = prefs.getString(KEY_PERFIL_ATUAL, null)
        set(v) = prefs.edit().putString(KEY_PERFIL_ATUAL, v).apply()

    val perfilAtual: TvPerfil? get() = perfilAtualId?.let { id -> perfis.firstOrNull { it.id == id } }

    /** Grava no perfil em uso o que a conexão aprendeu (IP, chave, MACs, modelo). */
    fun salvarAtualNoPerfil() {
        val id = perfilAtualId ?: return
        val ip = tvIp ?: return
        perfis = perfis.map { p ->
            if (p.id != id) p else p.copy(
                ip = ip, clientKey = clientKey ?: p.clientKey, macs = macAddresses.ifEmpty { p.macs },
                modelo = modelName ?: p.modelo, tls = useTls, ultimoUso = System.currentTimeMillis(),
            )
        }
    }

    /** Cria o perfil da TV conectada agora, com o nome escolhido, e o torna o atual. */
    fun criarPerfil(nome: String, uuid: String?): TvPerfil {
        val p = TvPerfil(
            id = UUID.randomUUID().toString(), nome = nome.trim(), ip = tvIp.orEmpty(), uuid = uuid,
            macs = macAddresses, clientKey = clientKey, modelo = modelName, tls = useTls,
            ultimoUso = System.currentTimeMillis(),
        )
        perfis = perfis + p
        perfilAtualId = p.id
        return p
    }

    /** Passa a usar este perfil: copia os dados dele para os campos da conexão. */
    fun ativarPerfil(p: TvPerfil, ip: String = p.ip) {
        tvIp = ip
        clientKey = p.clientKey
        macAddresses = p.macs
        modelName = p.modelo
        useTls = p.tls
        isPaired = !p.clientKey.isNullOrEmpty()
        perfilAtualId = p.id
        perfis = perfis.map { if (it.id == p.id) it.copy(ip = ip, ultimoUso = System.currentTimeMillis()) else it }
    }

    /** Prepara os campos para uma TV nova (ainda sem perfil): nada herdado da anterior. */
    fun iniciarTvNova(ip: String) {
        prefs.edit()
            .remove(KEY_CLIENT_KEY).remove(KEY_PAIRED).remove(KEY_MACS).remove(KEY_MODEL)
            .remove(KEY_TLS).putString(KEY_IP, ip).remove(KEY_PERFIL_ATUAL)
            .apply()
    }

    fun renomearPerfil(id: String, nome: String) {
        perfis = perfis.map { if (it.id == id) it.copy(nome = nome.trim()) else it }
    }

    fun removerPerfil(id: String) {
        perfis = perfis.filterNot { it.id == id }
        if (perfilAtualId == id) forgetTv()
    }

    // ---------------------------------------------------------------- UI

    /** controle preferido: true = modo mágico (touchpad), false = clássico (D-pad) */
    var magicMode: Boolean
        get() = prefs.getBoolean(KEY_MAGIC, false)
        set(v) = prefs.edit().putBoolean(KEY_MAGIC, v).apply()

    /** dicas do touchpad já aprendidas (legenda some depois do primeiro uso) */
    var touchpadHintsDone: Boolean
        get() = prefs.getBoolean(KEY_HINTS, false)
        set(v) = prefs.edit().putBoolean(KEY_HINTS, v).apply()

    /** IDs dos apps favoritos da home, em ordem (ex.: netflix,youtube) */
    var featuredIds: List<String>
        get() = prefs.getString(KEY_FEATURED, null)
            ?.split(",")?.filter { it.isNotBlank() }
            ?: emptyList()
        set(v) = prefs.edit()
            .putString(KEY_FEATURED, if (v.isEmpty()) null else v.joinToString(","))
            .apply()

    /** dica de long-press nas pílulas já usada */
    var pillsHintDone: Boolean
        get() = prefs.getBoolean(KEY_PILLS_HINT, false)
        set(v) = prefs.edit().putBoolean(KEY_PILLS_HINT, v).apply()

    // -------------------------------------------------- YouTube Lounge

    var ytScreenId: String?
        get() = prefs.getString(KEY_YT_SCREEN, null)
        set(v) = prefs.edit().putString(KEY_YT_SCREEN, v).apply()

    var ytToken: String?
        get() = prefs.getString(KEY_YT_TOKEN, null)
        set(v) = prefs.edit().putString(KEY_YT_TOKEN, v).apply()

    var ytName: String?
        get() = prefs.getString(KEY_YT_NAME, null)
        set(v) = prefs.edit().putString(KEY_YT_NAME, v).apply()

    var ytExpiration: Long
        get() = prefs.getLong(KEY_YT_EXP, 0L)
        set(v) = prefs.edit().putLong(KEY_YT_EXP, v).apply()

    val isYtPaired: Boolean get() = !ytScreenId.isNullOrEmpty()

    /** repositório GitHub (dono/repo) onde as releases de atualização ficam */
    var updateRepo: String?
        get() = prefs.getString(KEY_UPDATE_REPO, null) ?: DEFAULT_UPDATE_REPO
        set(v) = prefs.edit().putString(KEY_UPDATE_REPO, v?.trim()?.ifEmpty { null }).apply()

    /** chave da YouTube Data API (padrão do build via local.properties; trocável no overlay) */
    var ytApiKey: String?
        get() = prefs.getString(KEY_YT_API, null)
            ?.takeIf { it.isNotBlank() }
            ?: com.michelloliveira.controlelg.BuildConfig.YT_API_KEY
        set(v) = prefs.edit().putString(KEY_YT_API, v?.trim()?.ifEmpty { null }).apply()

    fun unpairYouTube() {
        prefs.edit()
            .remove(KEY_YT_SCREEN).remove(KEY_YT_TOKEN)
            .remove(KEY_YT_NAME).remove(KEY_YT_EXP)
            .apply()
    }

    /** ID único deste aparelho (identificação na sessão do Lounge) */
    val deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, null)
            ?: UUID.randomUUID().toString().also {
                prefs.edit().putString(KEY_DEVICE_ID, it).apply()
            }

    private companion object {
        const val KEY_IP = "tv_ip"
        const val KEY_PERFIS = "tv_perfis"
        const val KEY_PERFIL_ATUAL = "tv_perfil_atual"
        const val KEY_TLS = "tv_tls"
        const val KEY_CLIENT_KEY = "tv_client_key"
        const val KEY_MACS = "tv_macs"
        const val KEY_MODEL = "tv_model"
        const val KEY_PAIRED = "tv_paired"
        const val KEY_MAGIC = "ui_magic_mode"
        const val KEY_HINTS = "ui_touchpad_hints_done"
        const val KEY_FEATURED = "ui_featured_apps"
        const val KEY_PILLS_HINT = "ui_pills_hint_done"
        const val KEY_YT_SCREEN = "yt_screen_id"
        const val KEY_YT_TOKEN = "yt_lounge_token"
        const val KEY_YT_NAME = "yt_name"
        const val KEY_YT_EXP = "yt_expiration"
        const val KEY_YT_API = "yt_api_key"
        const val KEY_DEVICE_ID = "app_device_id"
        const val KEY_UPDATE_REPO = "update_repo"

        /** repositório padrão de atualizações */
        const val DEFAULT_UPDATE_REPO = "michellcosta/controle-lg"
    }
}
