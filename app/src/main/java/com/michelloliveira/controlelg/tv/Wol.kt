package com.michelloliveira.controlelg.tv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Wake-on-LAN: magic packet = 6 bytes 0xFF + MAC repetida 16x (102 bytes).
 *
 * Estratégia completa (validada em TV real):
 * - MACs conhecidos (Wi-Fi, cabo, P2P) + variantes MAC+1 (quirk de alguns LG)
 * - Alvos: broadcast geral, broadcast da sub-rede e UNICAST direto ao IP da
 *   TV — broadcasts costumam ser descartados pelo Wi-Fi do celular; o
 *   unicast chega (o roteador já sabe o MAC da TV do cache ARP).
 * - 4 rodadas espaçadas na porta 9.
 */
object Wol {

    suspend fun wake(macs: Collection<String>, tvIp: String? = null, repeats: Int = 4): Boolean =
        withContext(Dispatchers.IO) {
            val parsed = macs.mapNotNull { mac ->
                mac.replace(":", "").replace("-", "")
                    .takeIf { it.length == 12 }
                    ?.chunked(2)
                    ?.map { it.toInt(16).toByte() }
            }
            if (parsed.isEmpty()) return@withContext false

            // MAC+1: alguns LG escutam na interface sequencial
            val allMacs: List<List<Byte>> = buildList {
                addAll(parsed)
                parsed.forEach { mac ->
                    add(
                        mac.toMutableList().also { bytes ->
                            bytes[5] = (bytes[5] + 1).toByte()
                        }
                    )
                }
            }.distinct()

            val targets = mutableListOf("255.255.255.255")
            tvIp?.takeIf { it.count { c -> c == '.' } == 3 }?.let { ip ->
                targets.add(ip.substringBeforeLast(".") + ".255")
                targets.add(ip) // unicast direto — o caminho que funciona
            }

            DatagramSocket().use { socket ->
                RedeLocal.prender(socket) // senão, com VPN, o pacote não chega à rede da TV
                socket.broadcast = true
                repeat(repeats) {
                    for (macBytes in allMacs) {
                        val packet = ByteArray(102)
                        for (i in 0 until 6) packet[i] = 0xFF.toByte()
                        for (i in 0 until 16) {
                            for (j in 0 until 6) packet[6 + i * 6 + j] = macBytes[j]
                        }
                        for (host in targets) {
                            try {
                                val addr = InetAddress.getByName(host)
                                socket.send(DatagramPacket(packet, packet.size, addr, 9))
                            } catch (_: Exception) {
                                // tenta o próximo alvo
                            }
                        }
                    }
                    delay(150)
                }
            }
            true
        }
}
