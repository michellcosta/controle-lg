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

    private var ws: WebSocket? = null
    private var path: String? = null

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
        })
        return withTimeoutOrNull(6000) { opened.await() } ?: false
    }

    fun isConnected(): Boolean = ws != null

    private fun send(frame: String) {
        ws?.send(frame)
    }

    /** Mover o cursor. down=true = botão pressionado (arrastar) */
    fun move(dx: Int, dy: Int, down: Boolean = false) {
        send("type:move\ndx:$dx\ndy:$dy\ndown:${if (down) 1 else 0}\n\n")
    }

    /** Clique (equivale a OK) */
    fun click() {
        send("type:click\n\n")
    }

    /** Rolar (dois dedos) */
    fun scroll(dx: Int, dy: Int) {
        send("type:scroll\ndx:$dx\ndy:$dy\n\n")
    }

    /** Botão físico virtual: UP, DOWN, LEFT, RIGHT, ENTER, BACK, HOME, QMENU, RED, GREEN, ... */
    fun button(name: String) {
        send("type:button\nname:$name\n\n")
    }

    fun close() {
        ws?.close(1000, "bye")
        ws = null
        path = null
    }
}
