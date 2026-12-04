package com.michelloliveira.controlelg.tv

import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Cliente HTTP único do app: aceita o certificado self-signed da TV
 * (portas 3001/3000), com keepalive para o WebSocket não ser derrubado.
 * Usado tanto pelo protocolo SSAP quanto pelo Coil (ícones dos apps —
 * que vêm em https://IP:3001/... com o mesmo certificado).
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
}
