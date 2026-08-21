package com.klarity.debugkit.core

/** What a redacted header value is replaced with. */
const val REDACTED_PLACEHOLDER = "***REDACTED***"

/**
 * Return a copy of [headers] with the value of any redacted header replaced.
 * Redaction happens here, in shared code, BEFORE the event reaches the store —
 * so a secret never lives in memory or gets streamed to the web viewer.
 */
fun redactHeaderMap(headers: Map<String, String>): Map<String, String> =
    headers.mapValues { (name, value) ->
        if (DebugKit.isHeaderRedacted(name)) REDACTED_PLACEHOLDER else value
    }

/**
 * Mask the values of registered sensitive fields ([DebugKit.redactBodyFields]) inside a JSON
 * [body], recursively — objects nested in arrays and objects are walked too. Non-JSON bodies
 * (and anything that fails to parse) pass through unchanged. Like header redaction, this runs
 * BEFORE the event is built, so the secret never reaches the store or the web viewer.
 */
fun redactJsonBody(body: String?): String? {
    if (body.isNullOrBlank()) return body
    val trimmed = body.trim()
    if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return body
    return runCatching {
        val element = kotlinx.serialization.json.Json.parseToJsonElement(trimmed)
        kotlinx.serialization.json.Json.encodeToString(
            kotlinx.serialization.json.JsonElement.serializer(),
            redactElement(element),
        )
    }.getOrDefault(body)
}

private fun redactElement(element: kotlinx.serialization.json.JsonElement): kotlinx.serialization.json.JsonElement =
    when (element) {
        is kotlinx.serialization.json.JsonObject -> kotlinx.serialization.json.JsonObject(
            element.mapValues { (name, value) ->
                if (DebugKit.isBodyFieldRedacted(name)) {
                    kotlinx.serialization.json.JsonPrimitive(REDACTED_PLACEHOLDER)
                } else {
                    redactElement(value)
                }
            }
        )
        is kotlinx.serialization.json.JsonArray ->
            kotlinx.serialization.json.JsonArray(element.map { redactElement(it) })
        else -> element
    }

/** Result of trimming a body to a maximum length. */
data class TruncatedBody(val text: String?, val truncated: Boolean)

/** Trim [body] to [max] chars, appending a marker if anything was dropped. */
fun truncateBody(body: String?, max: Int = DebugKit.maxBodyChars): TruncatedBody {
    if (body == null) return TruncatedBody(null, false)
    return if (body.length > max) {
        TruncatedBody(body.take(max) + "…[truncated ${body.length - max} chars]", true)
    } else {
        TruncatedBody(body, false)
    }
}
