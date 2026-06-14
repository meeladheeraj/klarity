package com.klarity.debugkit.core

import kotlin.test.Test
import kotlin.test.assertTrue

class CurlExportTest {

    @Test
    fun buildsCurlWithMethodHeadersAndUrl() {
        val event = HttpEvent(
            id = "1", timestamp = 0, method = "GET",
            url = "https://api.example.com/users", statusCode = 200, durationMs = 10,
            requestHeaders = mapOf("Accept" to "application/json"),
        )
        val curl = event.toCurl()
        assertTrue(curl.startsWith("curl -X GET"), curl)
        assertTrue(curl.contains("-H 'Accept: application/json'"), curl)
        assertTrue(curl.contains("'https://api.example.com/users'"), curl)
    }

    @Test
    fun includesCapturedRequestBodyAsData() {
        val event = HttpEvent(
            id = "3", timestamp = 0, method = "POST", url = "https://x/y",
            statusCode = 201, durationMs = 4,
            requestBody = """{"name":"ada"}""",
        )
        assertTrue(event.toCurl().contains("""--data '{"name":"ada"}'"""), event.toCurl())
    }

    @Test
    fun omitsDataWhenNoRequestBody() {
        val event = HttpEvent(
            id = "4", timestamp = 0, method = "GET", url = "https://x/y",
            statusCode = 200, durationMs = 1,
        )
        assertTrue(!event.toCurl().contains("--data"), event.toCurl())
    }

    @Test
    fun escapesSingleQuotesInHeaderValues() {
        val event = HttpEvent(
            id = "2", timestamp = 0, method = "GET", url = "https://x/y",
            statusCode = 200, durationMs = 1,
            requestHeaders = mapOf("X-Note" to "it's fine"),
        )
        assertTrue(event.toCurl().contains("it'\\''s fine"), event.toCurl())
    }
}
