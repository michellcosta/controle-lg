package com.michelloliveira.controlelg.data

import android.content.Context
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
            .remove(KEY_MACS).remove(KEY_MODEL)
            .apply()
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
