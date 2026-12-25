package com.michelloliveira.controlelg.tv

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class PonteServerTest {
    private val recebidosNoServidor = CopyOnWriteArrayList<String>()
    private val conexoes = CopyOnWriteArrayList<Boolean>()
    private val server = PonteServer("abc123", { recebidosNoServidor += it }, { conexoes += it })
    private val http = OkHttpClient()

    @After fun fim() { server.parar() }

    private class Cli : WebSocketListener() {
        val msgs = CopyOnWriteArrayList<String>()
        val fechou = CountDownLatch(1)
        override fun onMessage(webSocket: WebSocket, text: String) { msgs += text }
        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(code, reason) }
        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { fechou.countDown() }
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { fechou.countDown() }
    }

    private fun conectar(porta: Int, cli: Cli) =
        http.newWebSocket(Request.Builder().url("http://127.0.0.1:$porta/").build(), cli)

    private fun esperar(cond: () -> Boolean) {
        val fim = System.currentTimeMillis() + 5000
        while (!cond() && System.currentTimeMillis() < fim) Thread.sleep(20)
    }

    @Test fun hello_certo_entra_e_troca_mensagens() {
        val porta = server.iniciar()
        val cli = Cli()
        val ws = conectar(porta, cli)
        ws.send("""{"t":"hello","token":"abc123","app":"saimo"}""")
        esperar { cli.msgs.isNotEmpty() }
        assertEquals("""{"t":"ok"}""", cli.msgs[0])
        assertTrue(server.conectado())
        ws.send("""{"t":"estado","e":{"tela":"home"}}""")
        esperar { recebidosNoServidor.isNotEmpty() }
        assertEquals("""{"t":"estado","e":{"tela":"home"}}""", recebidosNoServidor[0])
        assertTrue(server.enviar("""{"t":"ordem","ordem":{"acao":"playPausa"}}"""))
        esperar { cli.msgs.size >= 2 }
        assertEquals("""{"t":"ordem","ordem":{"acao":"playPausa"}}""", cli.msgs[1])
        ws.close(1000, null)
    }

    @Test fun payload_grande_passa_nos_dois_sentidos() {
        val porta = server.iniciar()
        val cli = Cli()
        val ws = conectar(porta, cli)
        ws.send("""{"t":"hello","token":"abc123"}""")
        esperar { cli.msgs.isNotEmpty() }
        val grande = "x".repeat(150_000)
        ws.send(grande)
        esperar { recebidosNoServidor.isNotEmpty() }
        assertEquals(grande, recebidosNoServidor[0])
        assertTrue(server.enviar(grande))
        esperar { cli.msgs.size >= 2 }
        assertEquals(grande, cli.msgs[1])
        ws.close(1000, null)
    }

    @Test fun token_errado_nao_entra() {
        val porta = server.iniciar()
        val cli = Cli()
        val ws = conectar(porta, cli)
        ws.send("""{"t":"hello","token":"errado"}""")
        assertTrue(cli.fechou.await(5, TimeUnit.SECONDS))
        assertFalse(server.conectado())
        assertTrue(conexoes.isEmpty())
        assertFalse(server.enviar("oi"))
        ws.cancel()
    }

    @Test fun mensagem_sem_hello_nao_entra() {
        val porta = server.iniciar()
        val cli = Cli()
        val ws = conectar(porta, cli)
        ws.send("""{"t":"ordem","ordem":{"acao":"x"}}""")
        assertTrue(cli.fechou.await(5, TimeUnit.SECONDS))
        assertTrue(recebidosNoServidor.isEmpty())
        ws.cancel()
    }

    @Test fun segunda_conexao_substitui_a_primeira() {
        val porta = server.iniciar()
        val a = Cli(); val b = Cli()
        val wa = conectar(porta, a)
        wa.send("""{"t":"hello","token":"abc123"}""")
        esperar { a.msgs.isNotEmpty() }
        val wb = conectar(porta, b)
        wb.send("""{"t":"hello","token":"abc123"}""")
        esperar { b.msgs.isNotEmpty() }
        assertTrue(a.fechou.await(5, TimeUnit.SECONDS))
        assertTrue(server.enviar("p/b"))
        esperar { b.msgs.size >= 2 }
        assertEquals("p/b", b.msgs[1])
        wb.close(1000, null)
    }

    @Test fun queda_avisa_desconexao() {
        val porta = server.iniciar()
        val cli = Cli()
        val ws = conectar(porta, cli)
        ws.send("""{"t":"hello","token":"abc123"}""")
        esperar { server.conectado() }
        ws.close(1000, null)
        esperar { conexoes.size >= 2 } // o callback vem logo depois de marcar como desconectado
        assertFalse(server.conectado())
        assertEquals(listOf(true, false), conexoes.toList())
    }
}
