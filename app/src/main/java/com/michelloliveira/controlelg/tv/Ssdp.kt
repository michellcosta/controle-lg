package com.michelloliveira.controlelg.tv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import javax.net.ssl.SSLSocket
import kotlin.coroutines.coroutineContext

data class DiscoveredTv(
    val ip: String,
    /** null quando a TV só foi achada pela sondagem de portas */
    val uuid: String?,
    /** nome que a própria TV anuncia (ex.: "webOS TV UQ801C0SB") */
    val nome: String? = null,
)

/** O celular não está em nenhuma rede local (não é "nenhuma TV encontrada"). */
class SemWifiException : IOException("Celular sem Wi-Fi. Conecte na mesma rede da TV e procure de novo.")

/**
 * Descoberta de TVs webOS na rede:
 * - SSDP (M-SEARCH multicast 239.255.255.250:1900) com o URN do second-screen
 *   do webOS, para evitar falsos positivos;
 * - sondagem das portas 3001/3000 na sub-rede, para as TVs que o multicast não
 *   alcança (roteador que filtra, repetidor). Só entra quem prova ser LG.
 */
object Ssdp {

    private const val SSDP_ADDR = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private const val ST_WEBOS = "urn:lge-com:service:webos-second-screen:1"

    /** instantes (ms) de cada M-SEARCH: UDP se perde, e TV em economia de energia ignora os primeiros */
    private val ENVIOS = longArrayOf(0, 120, 1000, 2000)

    /**
     * @param sondar também varre as portas da sub-rede (mais lento; para a busca pedida pela pessoa)
     * @param aoAchar recebe a lista acumulada a cada TV nova ou nome descoberto (fora da thread principal)
     */
    suspend fun discover(
        context: Context,
        timeoutMs: Long = 5000,
        sondar: Boolean = false,
        aoAchar: (List<DiscoveredTv>) -> Unit = {},
    ): List<DiscoveredTv> = withContext(Dispatchers.IO) {
        RedeLocal.iniciar(context)
        val local = RedeLocal.atual() ?: throw SemWifiException()

        val achadas = LinkedHashMap<String, DiscoveredTv>()
        fun juntar(tv: DiscoveredTv) = synchronized(achadas) {
            val antes = achadas[tv.ip]
            val nova = DiscoveredTv(tv.ip, tv.uuid ?: antes?.uuid, tv.nome ?: antes?.nome)
            if (nova != antes) {
                achadas[tv.ip] = nova
                aoAchar(achadas.values.toList())
            }
        }

        var falhaSsdp: IOException? = null
        coroutineScope {
            if (sondar) launch { sondarPortas(local, ::juntar) }
            try {
                ouvirSsdp(context, local, timeoutMs, this, ::juntar)
            } catch (e: IOException) {
                falhaSsdp = e // a sondagem ainda pode achar
            }
        }
        val lista = synchronized(achadas) { achadas.values.toList() }
        if (lista.isEmpty()) falhaSsdp?.let { throw it }
        lista
    }

    private suspend fun ouvirSsdp(
        context: Context,
        local: RedeLocal.Local,
        timeoutMs: Long,
        escopo: CoroutineScope,
        juntar: (DiscoveredTv) -> Unit,
    ) {
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        val lock = wifi?.createMulticastLock("controlelg_ssdp")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        try {
            MulticastSocket(0).use { socket ->
                RedeLocal.prender(socket)
                try { local.interfaceRede?.let { socket.networkInterface = it } } catch (_: Exception) {}
                socket.timeToLive = 4
                socket.soTimeout = 100
                val search = (
                    "M-SEARCH * HTTP/1.1\r\n" +
                        "HOST: $SSDP_ADDR:$SSDP_PORT\r\n" +
                        "MAN: \"ssdp:discover\"\r\n" +
                        "MX: 2\r\n" +
                        "ST: $ST_WEBOS\r\n\r\n"
                    ).toByteArray(Charsets.UTF_8)
                val group = InetAddress.getByName(SSDP_ADDR)

                val vistas = HashSet<String>()
                val buf = ByteArray(2048)
                val inicio = System.currentTimeMillis()
                var enviados = 0
                while (true) {
                    coroutineContext.ensureActive()
                    val passou = System.currentTimeMillis() - inicio
                    if (passou >= timeoutMs) break
                    if (enviados < ENVIOS.size && passou >= ENVIOS[enviados]) {
                        enviados++
                        try {
                            socket.send(DatagramPacket(search, search.size, group, SSDP_PORT))
                        } catch (e: IOException) {
                            // Wi-Fi trocando de rede: os próximos envios ainda podem passar
                            if (enviados == ENVIOS.size && vistas.isEmpty()) throw e
                        }
                    }
                    val pkt = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(pkt)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val text = String(buf, 0, pkt.length, Charsets.UTF_8)
                    if (!text.contains("webos-second-screen", ignoreCase = true)) continue
                    val ip = pkt.address.hostAddress ?: continue
                    if (!vistas.add(ip)) continue
                    val uuid = Regex("uuid:([0-9a-fA-F\\-]{8,})").find(text)?.groupValues?.get(1)
                    juntar(DiscoveredTv(ip, uuid))
                    val descricao = Regex("(?im)^location:\\s*(\\S+)").find(text)?.groupValues?.get(1)
                    if (descricao != null) {
                        escopo.launch(Dispatchers.IO) {
                            lerNome(local, ip, descricao)?.let { juntar(DiscoveredTv(ip, uuid, it)) }
                        }
                    }
                }
            }
        } finally {
            lock?.release()
        }
    }

    /** Nome no XML de descrição da TV: `<friendlyName>[LG] webOS TV UQ801C0SB</friendlyName>`. */
    private fun lerNome(local: RedeLocal.Local, ip: String, endereco: String): String? = try {
        val url = URL(endereco)
        // só busca na própria TV que respondeu, nunca em endereço de terceiros
        if (url.protocol != "http" || url.host != ip) {
            null
        } else {
            val con = local.rede?.openConnection(url) ?: url.openConnection()
            con.connectTimeout = 1500
            con.readTimeout = 1500
            val xml = con.getInputStream().use { inp ->
                val buf = ByteArray(16 * 1024)
                var n = 0
                while (n < buf.size) {
                    val lidos = inp.read(buf, n, buf.size - n)
                    if (lidos < 0) break
                    n += lidos
                }
                String(buf, 0, n, Charsets.UTF_8)
            }
            Regex("<friendlyName>([^<]+)</friendlyName>").find(xml)?.groupValues?.get(1)
                ?.replace("[LG]", "")
                ?.replace("&lt;", "<")?.replace("&gt;", ">")
                ?.replace("&quot;", "\"")?.replace("&apos;", "'")?.replace("&amp;", "&")
                ?.trim()?.take(40)
                ?.takeIf { it.isNotEmpty() }
        }
    } catch (_: Exception) {
        null
    }

    private suspend fun sondarPortas(local: RedeLocal.Local, juntar: (DiscoveredTv) -> Unit) = coroutineScope {
        val vagas = Dispatchers.IO.limitedParallelism(64)
        vizinhos(local).forEach { ip ->
            launch(vagas) {
                if (ehTvLg(local, ip)) juntar(DiscoveredTv(ip, null))
            }
        }
    }

    /** IPs da sub-rede do celular (no máximo os 254 do mesmo /24), menos o dele. */
    internal fun vizinhos(local: RedeLocal.Local): List<String> {
        val b = local.ip.address
        val eu = ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or
            ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF)
        val prefixo = local.prefixo.coerceIn(24, 30)
        val tamanho = 1 shl (32 - prefixo)
        val base = eu and (tamanho - 1).inv()
        return (1 until tamanho - 1).map { base + it }.filter { it != eu }.map {
            "${it ushr 24 and 0xFF}.${it ushr 16 and 0xFF}.${it ushr 8 and 0xFF}.${it and 0xFF}"
        }
    }

    /**
     * Porta aberta não basta (3000 é comum em servidores): a TV prova que é LG
     * pelo certificado da 3001 ou, nas antigas, pelo "Hello world" da 3000.
     */
    private fun ehTvLg(local: RedeLocal.Local, ip: String): Boolean {
        abrir(local, ip, 3001)?.use { s ->
            try {
                val tls = TvNetwork.client.sslSocketFactory.createSocket(s, ip, 3001, true) as SSLSocket
                tls.soTimeout = 3000
                tls.startHandshake()
                val dono = (tls.session.peerCertificates.firstOrNull() as? java.security.cert.X509Certificate)
                    ?.let { it.subjectX500Principal.name + it.issuerX500Principal.name }.orEmpty()
                if (dono.contains("LG Electronics", true) || dono.contains("LGE", true)) return true
                if (dizHelloWorld(tls, ip)) return true
            } catch (_: Exception) {
                // não é TLS ou a TV recusou: ainda vale tentar a 3000
            }
        }
        abrir(local, ip, 3000)?.use { s ->
            try {
                s.soTimeout = 2000
                return dizHelloWorld(s, ip)
            } catch (_: Exception) {
            }
        }
        return false
    }

    private fun abrir(local: RedeLocal.Local, ip: String, porta: Int): Socket? {
        val s = Socket()
        return try {
            try { local.rede?.bindSocket(s) } catch (_: Exception) {}
            s.connect(InetSocketAddress(ip, porta), 900)
            s
        } catch (_: Exception) {
            try { s.close() } catch (_: Exception) {}
            null
        }
    }

    private fun dizHelloWorld(s: Socket, ip: String): Boolean {
        s.getOutputStream().apply {
            write("GET / HTTP/1.1\r\nHost: $ip\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
            flush()
        }
        val buf = ByteArray(1024)
        var n = 0
        while (n < buf.size) {
            val lidos = s.getInputStream().read(buf, n, buf.size - n)
            if (lidos < 0) break
            n += lidos
            if (String(buf, 0, n, Charsets.US_ASCII).contains("Hello world")) return true
        }
        return false
    }
}
