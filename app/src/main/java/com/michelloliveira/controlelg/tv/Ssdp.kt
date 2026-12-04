package com.michelloliveira.controlelg.tv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class DiscoveredTv(
    val ip: String,
    val uuid: String?,
)

/**
 * Descoberta de TVs webOS na rede via SSDP (M-SEARCH multicast 239.255.255.250:1900).
 * Usa o URN específico do second-screen do webOS para evitar falsos positivos.
 */
object Ssdp {

    private const val SSDP_ADDR = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private const val ST_WEBOS = "urn:lge-com:service:webos-second-screen:1"

    suspend fun discover(context: Context, timeoutMs: Long = 5000): List<DiscoveredTv> =
        withContext(Dispatchers.IO) {
            val results = LinkedHashMap<String, DiscoveredTv>()
            val wifi =
                context.applicationContext.getSystemService(WifiManager::class.java)
            val lock = wifi?.createMulticastLock("controlelg_ssdp")?.apply {
                setReferenceCounted(false)
                acquire()
            }
            try {
                DatagramSocket().use { socket ->
                    socket.soTimeout = 250
                    socket.broadcast = true
                    val search = (
                        "M-SEARCH * HTTP/1.1\r\n" +
                            "HOST: $SSDP_ADDR:$SSDP_PORT\r\n" +
                            "MAN: \"ssdp:discover\"\r\n" +
                            "MX: 3\r\n" +
                            "ST: $ST_WEBOS\r\n\r\n"
                        ).toByteArray(Charsets.UTF_8)
                    val group = InetAddress.getByName(SSDP_ADDR)

                    // dois M-SEARCH espaçados; algumas TVs só respondem ao segundo
                    repeat(2) {
                        socket.send(DatagramPacket(search, search.size, group, SSDP_PORT))
                        delay(120)
                    }

                    val buf = ByteArray(2048)
                    val deadline = System.currentTimeMillis() + timeoutMs
                    while (System.currentTimeMillis() < deadline) {
                        val pkt = DatagramPacket(buf, buf.size)
                        try {
                            socket.receive(pkt)
                        } catch (e: SocketTimeoutException) {
                            continue
                        }
                        val text = String(buf, 0, pkt.length, Charsets.UTF_8)
                        val isWebos = text.contains("webos-second-screen", ignoreCase = true) ||
                            text.contains(":3000") || text.contains(":3001")
                        if (!isWebos) continue
                        val ip = pkt.address.hostAddress ?: continue
                        if (results.containsKey(ip)) continue
                        val uuid = Regex("uuid:([0-9a-fA-F\\-]{8,})").find(text)
                            ?.groupValues?.get(1)
                        results[ip] = DiscoveredTv(ip, uuid)
                    }
                }
            } finally {
                lock?.release()
            }
            results.values.toList()
        }
}
