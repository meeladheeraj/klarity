package com.klarity.debugkit.server

import com.klarity.debugkit.core.DebugEvent
import com.klarity.debugkit.core.EventStore
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.request.queryString
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val json = Json { encodeDefaults = true }

/**
 * Starts an embedded web server (non-blocking) that serves the viewer page at `/` and
 * streams [store] over a WebSocket at `/events`. The browser holds no state — every change
 * to the store's StateFlow is serialized to JSON and pushed down the socket.
 *
 * Captured traffic can contain sensitive data, so two knobs bound the exposure:
 * - [host]: defaults to all interfaces (`0.0.0.0`) so a laptop on the same Wi-Fi can
 *   connect — pass `"127.0.0.1"` to keep the viewer local to the device only.
 * - [token]: when set, every request must carry `?token=<value>` (the page keeps it in
 *   its WebSocket URL automatically) — open `http://<ip>:8080/?token=<value>`.
 */
fun startDebugServer(
    store: EventStore,
    port: Int = 8080,
    host: String = "0.0.0.0",
    token: String? = null,
) {
    fun authorized(query: String?): Boolean =
        token == null || query?.split('&')?.contains("token=$token") == true

    embeddedServer(CIO, host = host, port = port) {
        install(WebSockets)
        routing {
            get("/") {
                if (!authorized(call.request.queryString())) {
                    call.respondText("unauthorized", status = HttpStatusCode.Unauthorized)
                    return@get
                }
                call.respondText(WEB_VIEWER_HTML, ContentType.Text.Html)
            }
            webSocket("/events") {
                if (!authorized(call.request.queryString())) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "unauthorized"))
                    return@webSocket
                }
                try {
                    // collect never completes — it streams the current list and every update.
                    store.events.collect { events: List<DebugEvent> ->
                        send(Frame.Text(json.encodeToString(events)))
                    }
                } catch (_: Throwable) {
                    // client disconnected; let the handler coroutine end quietly.
                }
            }
        }
    }.start(wait = false)
    val suffix = token?.let { "/?token=$it" } ?: ""
    println("[server] web viewer at http://localhost:$port$suffix")
}
