package com.klarity.debugkit.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

private val prettyJson = Json { prettyPrint = true; prettyPrintIndent = "  " }
private val parseJson = Json { ignoreUnknownKeys = true }

/**
 * Best-effort pretty-print of a JSON string. If [raw] parses as JSON, it's re-emitted with
 * 2-space indentation; otherwise the original string is returned unchanged (so non-JSON
 * bodies — form-encoded, plain text, HTML — pass through untouched).
 */
fun prettyPrintJson(raw: String?): String? {
    if (raw.isNullOrBlank()) return raw
    // Only treat object/array payloads as JSON. A bare token like `name=ada&age=36` would
    // otherwise be parsed as a JSON string primitive and come back wrapped in quotes.
    val trimmed = raw.trim()
    if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return raw
    return runCatching {
        val element: JsonElement = parseJson.parseToJsonElement(trimmed)
        prettyJson.encodeToString(JsonElement.serializer(), element)
    }.getOrDefault(raw)
}
