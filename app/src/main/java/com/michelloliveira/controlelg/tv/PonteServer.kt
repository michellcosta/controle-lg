package com.michelloliveira.controlelg.tv

import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64

/**
 * Servidor WebSocket mínimo (RFC 6455) para a "ponte" com o Saimo TV.
 *
 * A TV não consegue abrir porta, então o celular é o servidor: o Saimo
 * conecta (o endereço vai na ordem de launch) e manda o primeiro frame
 * `{"t":"hello","token":"..."}`. Só quem sabe o token entra; uma conexão
 * por vez (a nova substitui a antiga). Sem dependências externas.
 *
 * Só texto: ping/pong/close tratados, fragmentação aceita, payload de até 2 MB.
 */
class PonteServer(
    private val token: String,
    private val aoTexto: (String) -> Unit,
    /** IP da TV ativa: só ela entra na ponte (null = qualquer um). Evita a TV/navegador da troca anterior voltar sozinho. */
    private val ipEsperado: () -> String? = { null },
    private val aoConexao: (Boolean) -> Unit,
) {
    private var servidor: ServerSocket? = null
    @Volatile private var atual: Conn? = null

    /** Abre numa porta livre e devolve a porta. */
    fun iniciar(): Int {
        servidor?.let { return it.localPort }
        val s = ServerSocket()
        s.reuseAddress = true
        s.bind(InetSocketAddress(0))
        servidor = s
        Thread({ aceitar(s) }, "ponte-accept").apply { isDaemon = true }.start()
        return s.localPort
    }

    val porta: Int get() = servidor?.localPort ?: 0

    fun conectado(): Boolean = atual != null

    /** Manda um texto ao Saimo; false se ninguém está conectado. */
    fun enviar(texto: String): Boolean {
        val c = atual ?: return false
        return c.enviarFrame(OP_TEXTO, texto.toByteArray(Charsets.UTF_8))
    }

    /** Solta só a conexão atual (o servidor e o token ficam): usado ao trocar de TV, para a nova poder entrar. */
    fun soltarConexao() {
        val c = atual
        atual = null // antes de fechar: o encerramento não conta como "ponte caiu"
        c?.fechar()
    }

    fun parar() {
        try { servidor?.close() } catch (_: Exception) {}
        servidor = null
        atual?.fechar()
        atual = null
    }

    private fun aceitar(s: ServerSocket) {
        while (!s.isClosed) {
            val sock = try { s.accept() } catch (_: Exception) { break }
            Thread({ atender(sock) }, "ponte-conn").apply { isDaemon = true }.start()
        }
    }

    private class Conn(val sock: Socket) {
        private val out = sock.getOutputStream()

        fun enviarFrame(op: Int, payload: ByteArray): Boolean = synchronized(this) {
            try {
                out.write(0x80 or op)
                val n = payload.size
                when {
                    n < 126 -> out.write(n)
                    n < 65536 -> { out.write(126); out.write(n shr 8); out.write(n and 0xFF) }
                    else -> {
                        out.write(127)
                        for (i in 7 downTo 0) out.write(((n.toLong() shr (8 * i)) and 0xFF).toInt())
                    }
                }
                out.write(payload)
                out.flush()
                true
            } catch (_: Exception) {
                false
            }
        }

        fun fechar() {
            try { enviarFrame(OP_FECHAR, ByteArray(0)) } catch (_: Exception) {}
            try { sock.close() } catch (_: Exception) {}
        }
    }

    private fun atender(sock: Socket) {
        val conn = Conn(sock)
        var autenticado = false
        try {
            sock.tcpNoDelay = true
            sock.soTimeout = 15_000 // sem hello em 15 s, solta
            val inp = BufferedInputStream(sock.getInputStream())
            val chave = lerHandshake(inp) ?: return
            val aceite = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-1").digest((chave + GUID).toByteArray(Charsets.US_ASCII)),
            )
            sock.getOutputStream().apply {
                write(
                    ("HTTP/1.1 101 Switching Protocols\r\n" +
                        "Upgrade: websocket\r\nConnection: Upgrade\r\n" +
                        "Sec-WebSocket-Accept: $aceite\r\n\r\n").toByteArray(Charsets.US_ASCII),
                )
                flush()
            }

            val acumulado = java.io.ByteArrayOutputStream()
            while (true) {
                val b0 = inp.read()
                if (b0 < 0) break
                val b1 = inp.read()
                if (b1 < 0) break
                val fin = b0 and 0x80 != 0
                val op = b0 and 0x0F
                val mascarado = b1 and 0x80 != 0
                var len = (b1 and 0x7F).toLong()
                if (len == 126L) len = ((inp.read() shl 8) or inp.read()).toLong()
                else if (len == 127L) {
                    len = 0
                    repeat(8) { len = (len shl 8) or inp.read().toLong() }
                }
                if (len < 0 || len > MAX_PAYLOAD) break
                val mascara = ByteArray(4)
                if (mascarado) lerTudo(inp, mascara)
                val payload = ByteArray(len.toInt())
                lerTudo(inp, payload)
                if (mascarado) for (i in payload.indices) payload[i] = (payload[i].toInt() xor mascara[i % 4].toInt()).toByte()

                when (op) {
                    OP_FECHAR -> break
                    OP_PING -> conn.enviarFrame(OP_PONG, payload)
                    OP_PONG -> {}
                    OP_TEXTO, OP_CONT -> {
                        if (op == OP_TEXTO) acumulado.reset()
                        acumulado.write(payload)
                        if (acumulado.size() > MAX_PAYLOAD) break
                        if (fin) {
                            val texto = acumulado.toString("UTF-8")
                            acumulado.reset()
                            if (!autenticado) {
                                // primeiro frame tem que ser o hello com o token certo
                                if (!texto.contains("\"hello\"") || !texto.contains("\"token\":\"$token\"")) break
                                val esperado = ipEsperado()
                                if (esperado != null && sock.inetAddress?.hostAddress != esperado) break
                                autenticado = true
                                sock.soTimeout = 0
                                atual?.takeIf { it !== conn }?.fechar()
                                atual = conn
                                conn.enviarFrame(OP_TEXTO, "{\"t\":\"ok\"}".toByteArray())
                                aoConexao(true)
                            } else {
                                aoTexto(texto)
                            }
                        }
                    }
                    else -> {}
                }
            }
        } catch (_: Exception) {
            // conexão caiu ou mandou lixo: só encerra
        } finally {
            val eraAtual = atual === conn
            if (eraAtual) atual = null
            try { sock.close() } catch (_: Exception) {}
            if (eraAtual) aoConexao(false)
        }
    }

    private fun lerHandshake(inp: InputStream): String? {
        val sb = StringBuilder()
        while (sb.length < 8192) {
            val c = inp.read()
            if (c < 0) return null
            sb.append(c.toChar())
            if (sb.endsWith("\r\n\r\n")) break
        }
        val m = Regex("(?i)sec-websocket-key:\\s*(\\S+)").find(sb) ?: return null
        return m.groupValues[1]
    }

    private fun lerTudo(inp: InputStream, buf: ByteArray) {
        var off = 0
        while (off < buf.size) {
            val n = inp.read(buf, off, buf.size - off)
            if (n < 0) throw EOFException()
            off += n
        }
    }

    companion object {
        private const val GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        private const val OP_CONT = 0x0
        private const val OP_TEXTO = 0x1
        private const val OP_FECHAR = 0x8
        private const val OP_PING = 0x9
        private const val OP_PONG = 0xA
        private const val MAX_PAYLOAD = 2L * 1024 * 1024

        /** IPv4 do celular na rede local (Wi-Fi primeiro). */
        fun ipLocal(): String? {
            val candidatos = mutableListOf<Pair<Int, String>>()
            val ifs = try { NetworkInterface.getNetworkInterfaces() } catch (_: Exception) { null } ?: return null
            for (ni in ifs) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses) {
                    if (addr is java.net.Inet4Address && addr.isSiteLocalAddress) {
                        val ordem = if (ni.name.startsWith("wlan")) 0 else 1
                        candidatos += ordem to (addr as InetAddress).hostAddress!!
                    }
                }
            }
            return candidatos.minByOrNull { it.first }?.second
        }
    }
}
