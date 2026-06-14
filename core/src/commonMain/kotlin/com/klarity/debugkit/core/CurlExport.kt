package com.klarity.debugkit.core

/**
 * Render an [HttpEvent] as a copy-pasteable `curl` command (plan: "Share-as-cURL export").
 *
 * - Headers come from the stored event, so redacted ones (e.g. `Authorization`) show the
 *   placeholder — safe to share, but you'd restore the secret to actually replay it.
 * - A captured request body is emitted as `--data` so `POST`/`PUT` payloads replay too.
 */
fun HttpEvent.toCurl(): String = buildString {
    append("curl -X ").append(method)
    for ((name, value) in requestHeaders) {
        append(" \\\n  -H '").append(name).append(": ").append(value.shellEscaped()).append("'")
    }
    requestBody?.takeIf { it.isNotEmpty() }?.let { body ->
        append(" \\\n  --data '").append(body.shellEscaped()).append("'")
    }
    append(" \\\n  '").append(url.shellEscaped()).append("'")
}

/** Escape a value for safe inclusion inside shell single-quotes (`'` -> `'\''`). */
private fun String.shellEscaped(): String = replace("'", "'\\''")
