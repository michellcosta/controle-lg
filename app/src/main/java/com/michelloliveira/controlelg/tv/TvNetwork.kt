package com.michelloliveira.controlelg.tv

import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Clientes HTTP do app:
 * - [client]: aceita o certificado self-signed da TV (portas 3001/3000) e é
 *   USADO SÓ PARA A TV — SSAP/WebSocket, ponteiro e o Coil (ícones dos apps,
 *   que vêm em https://IP:3001/... com o mesmo certificado).
 * - [internet]: TLS normal, para Google/GitHub/YouTube — nunca aceita
 *   certificado inválido (tráfego externo continua protegido em Wi-Fi pública).
 */
object TvNetwork {

    val trustAllTrustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .pingInterval(10, TimeUnit.SECONDS) // TV derruba socket parado
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .apply {
                val sslContext = SSLContext.getInstance("TLS")
                sslContext.init(
                    null,
                    arrayOf<TrustManager>(trustAllTrustManager),
                    SecureRandom(),
                )
                sslSocketFactory(sslContext.socketFactory, trustAllTrustManager)
            }
            .hostnameVerifier { _, _ -> true } // certificado self-signed da TV
            .build()
    }

    /** Cliente validado para serviços de internet (nunca trust-all). */
    val internet: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
