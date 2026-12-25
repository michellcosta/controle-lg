package com.michelloliveira.controlelg.tv

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Socket
import javax.net.SocketFactory

/**
 * A rede em que a TV está: Wi-Fi (ou cabo), nunca VPN nem dados móveis.
 *
 * Sem prender os sockets a ela, o Android usa a rede "padrão" — que é a VPN,
 * ou os dados móveis quando o Wi-Fi está sem internet — e a TV não é achada.
 */
object RedeLocal {

    /** Endereço do celular na rede da TV. [rede] é nula quando o celular é o roteador (hotspot). */
    class Local(val rede: Network?, val ip: Inet4Address, val prefixo: Int, val interfaceRede: NetworkInterface?)

    @Volatile private var cm: ConnectivityManager? = null

    fun iniciar(context: Context) {
        cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
    }

    /** null = sem Wi-Fi, sem cabo e sem hotspot ligado. */
    fun atual(): Local? = daRedeConectada() ?: doHotspot()

    @Suppress("DEPRECATION") // allNetworks: sem substituto síncrono
    private fun daRedeConectada(): Local? {
        val c = cm ?: return null
        for (rede in c.allNetworks) {
            val cap = c.getNetworkCapabilities(rede) ?: continue
            // a VPN também declara o transporte de baixo (Wi-Fi): fica de fora
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
            if (!cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            ) continue
            val lp = c.getLinkProperties(rede) ?: continue
            val end = lp.linkAddresses.firstOrNull { it.address is Inet4Address } ?: continue
            val ni = try { lp.interfaceName?.let(NetworkInterface::getByName) } catch (_: Exception) { null }
            return Local(rede, end.address as Inet4Address, end.prefixLength, ni)
        }
        return null
    }

    /** Celular compartilhando a internet: a TV está ligada nele, e não há "rede Wi-Fi" para o Android. */
    private fun doHotspot(): Local? = try {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && Regex("^(wlan|swlan|ap|softap)\\d*").containsMatchIn(it.name) }
            .flatMap { ni -> ni.interfaceAddresses.asSequence().map { ni to it } }
            .firstOrNull { (_, a) -> a.address.let { it is Inet4Address && it.isSiteLocalAddress } }
            ?.let { (ni, a) -> Local(null, a.address as Inet4Address, a.networkPrefixLength.toInt(), ni) }
    } catch (_: Exception) {
        null
    }

    fun prender(s: Socket) {
        // VPN que proíbe sair por fora dela recusa: segue pela rede padrão
        try { atual()?.rede?.bindSocket(s) } catch (_: Exception) {}
    }

    fun prender(s: DatagramSocket) {
        try { atual()?.rede?.bindSocket(s) } catch (_: Exception) {}
    }

    /** Para o OkHttp que fala com a TV. */
    val fabrica: SocketFactory = object : SocketFactory() {
        override fun createSocket() = Socket().also { prender(it) }
        override fun createSocket(host: String?, port: Int) = SocketFactory.getDefault().createSocket(host, port)
        override fun createSocket(host: String?, port: Int, local: InetAddress?, localPort: Int) =
            SocketFactory.getDefault().createSocket(host, port, local, localPort)
        override fun createSocket(host: InetAddress?, port: Int) = SocketFactory.getDefault().createSocket(host, port)
        override fun createSocket(host: InetAddress?, port: Int, local: InetAddress?, localPort: Int) =
            SocketFactory.getDefault().createSocket(host, port, local, localPort)
    }
}
