package com.michelloliveira.controlelg.tv

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * Segundo WebSocket da TV (socket de ponteiro), obtido via
 * `ssap://com.webos.service.networkinput/getPointerInputSocket`.
 *
 * Protocolo baseado em LINHAS `chave:valor` terminadas por linha em branco —
 * não é JSON. Ex.: "type:move\ndx:10\ndy:0\ndown:0\n\n"
 */
class PointerClient(private val http: OkHttpClient) {

    @Volatile private var ws: WebSocket? = null
    @Volatile private var path: String? = null

    suspend fun ensureConnected(socketPath: String): Boolean {
        if (ws != null && path == socketPath) return true
        close()
        path = socketPath
        val opened = CompletableDeferred<Boolean>()
        val request = Request.Builder().url(socketPath).build()
        ws = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened.complete(true)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                opened.complete(false)
                ws = null
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                // TV fechou o socket (ex.: tela apagada): não está mais conectado —
                // sem isso isConnected() continuava true e os botões "sumiam"
                ws = null
            }
        })
        return withTimeoutOrNull(6000) { opened.await() } ?: false
    }

    fun isConnected(): Boolean = ws != null

    /** Envia um frame; devolve false se não há socket aberto */
    private fun send(frame: String): Boolean = ws?.send(frame) ?: false

    /** Mover o cursor. down=true = botão pressionado (arrastar) */
    fun move(dx: Int, dy: Int, down: Boolean = false): Boolean =
        send("type:move\ndx:$dx\ndy:$dy\ndown:${if (down) 1 else 0}\n\n")

    /** Clique (equivale a OK) */
    fun click(): Boolean = send("type:click\n\n")

    /** Rolar (dois dedos) */
    fun scroll(dx: Int, dy: Int): Boolean = send("type:scroll\ndx:$dx\ndy:$dy\n\n")

    /** Botão físico virtual: UP, DOWN, LEFT, RIGHT, ENTER, BACK, HOME, QMENU, RED, GREEN, ... */
    fun button(name: String): Boolean = send("type:button\nname:$name\n\n")

    fun close() {
        ws?.close(1000, "bye")
        ws = null
        path = null
    }
}
