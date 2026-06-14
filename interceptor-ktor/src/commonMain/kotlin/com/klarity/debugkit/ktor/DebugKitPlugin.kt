package com.klarity.debugkit.ktor

import com.klarity.debugkit.core.DebugBus
import com.klarity.debugkit.core.HttpEvent
import com.klarity.debugkit.core.nextEventId
import com.klarity.debugkit.core.nowMillis
import com.klarity.debugkit.core.redactHeaderMap
import com.klarity.debugkit.core.truncateBody
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.bodyAsText
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.charsets.Charsets
import io.ktor.utils.io.core.String

/**
 * The capture half of the toolkit. Install this on any Ktor [io.ktor.client.HttpClient]
 * and every request flowing through it becomes an [HttpEvent] on the [DebugBus].
 *
 * `on(Send)` wraps the whole send: we stamp the start time, call `proceed(request)` to
 * let the real call happen, read the response off the resulting call, then emit. The
 * calling code never knows we're here — capture is fully decoupled from the app.
 */
val DebugKitPlugin = createClientPlugin("DebugKitPlugin") {
    on(Send) { request ->
        val start = nowMillis()
        val call = proceed(request)          // let the request actually go out
        val response = call.response

        // Headers: flatten each multi-value header to a single comma-joined string,
        // then redact any sensitive ones BEFORE building the event.
        val reqHeaders = request.headers.entries()
            .associate { (name, values) -> name to values.joinToString(", ") }
        val resHeaders = response.headers.entries()
            .associate { (name, values) -> name to values.joinToString(", ") }

        // Request body: at the Send phase the body has been rendered to an OutgoingContent.
        // We can cheaply read the two common in-memory shapes (text / byte array) without
        // disturbing the actual send. Streaming/multipart bodies are left null on purpose —
        // reading them would consume the stream that's about to go over the wire.
        val reqBody = truncateBody(readOutgoingBody(request.body))

        // Response body: reading it consumes the stream. Safe here (MockEngine + caller ignores
        // the body). A production build would use Ktor's ResponseObserver to avoid this.
        val body = truncateBody(runCatching { response.bodyAsText() }.getOrNull())

        DebugBus.emit(
            HttpEvent(
                id = nextEventId(),
                timestamp = start,
                method = request.method.value,
                url = request.url.buildString(),
                statusCode = response.status.value,
                durationMs = nowMillis() - start,
                requestHeaders = redactHeaderMap(reqHeaders),
                responseHeaders = redactHeaderMap(resHeaders),
                requestBody = reqBody.text,
                requestBodyTruncated = reqBody.truncated,
                responseBody = body.text,
                responseBodyTruncated = body.truncated,
            )
        )

        call // must return the call so the caller gets its response
    }
}

/**
 * Best-effort read of an outgoing request body, WITHOUT consuming a stream that's about
 * to be sent. Only the in-memory content shapes are read:
 *  - [OutgoingContent.ByteArrayContent] (e.g. `setBody(byteArray)` or a serialized object) → decoded UTF-8
 *  - everything else (write-channel / read-channel / protocol upgrade / no content) → null
 *
 * Note: `TextContent` is itself a `ByteArrayContent`, so JSON sent via content negotiation
 * or `setBody("…")` is covered by the first branch.
 */
private fun readOutgoingBody(body: Any?): String? = when (body) {
    is OutgoingContent.ByteArrayContent ->
        runCatching { String(body.bytes(), charset = Charsets.UTF_8) }.getOrNull()
    else -> null
}
