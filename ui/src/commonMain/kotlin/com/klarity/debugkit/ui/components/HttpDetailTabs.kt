@file:Suppress("DEPRECATION") // Material3 TabRow → PrimaryTabRow; the simple TabRow is fine here.

package com.klarity.debugkit.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.klarity.debugkit.core.HttpEvent
import com.klarity.debugkit.core.prettyPrintJson
import com.klarity.debugkit.core.toCurl
import com.klarity.debugkit.ui.asHeaderText

/**
 * The expanded detail for an [HttpEvent], split into focused tabs:
 *  - Request — method, the FULL url (no truncation), status, duration
 *  - Headers — request + response headers, each in its own block
 *  - Body    — request + response bodies (JSON pretty-printed, truncation flagged)
 *  - cURL    — a copy-pasteable curl command
 */
@Composable
internal fun HttpDetailTabs(event: HttpEvent) {
    var tab by remember(event.id) { mutableStateOf(0) }
    val titles = listOf("Request", "Headers", "Body", "cURL")

    Column(Modifier.padding(top = 4.dp)) {
        TabRow(selectedTabIndex = tab) {
            titles.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(title) },
                )
            }
        }
        when (tab) {
            0 -> {
                DetailBlock("Method", event.method)
                DetailBlock("URL", event.url) // full URL, wraps — not truncated like the row
                DetailBlock("Status", event.statusCode?.toString() ?: "(no response)")
                DetailBlock("Duration", "${event.durationMs} ms")
            }
            1 -> {
                DetailBlock("Request headers", event.requestHeaders.asHeaderText().ifBlank { "(none)" })
                DetailBlock("Response headers", event.responseHeaders.asHeaderText().ifBlank { "(none)" })
            }
            2 -> {
                DetailBlock("Request body", bodyText(event.requestBody, event.requestBodyTruncated))
                DetailBlock("Response body", bodyText(event.responseBody, event.responseBodyTruncated))
            }
            else -> DetailBlock("cURL", event.toCurl())
        }
    }
}

/** Pretty-print a body if it's JSON, and flag truncation explicitly. */
private fun bodyText(body: String?, truncated: Boolean): String {
    if (body.isNullOrEmpty()) return "(none)"
    val pretty = prettyPrintJson(body) ?: body
    return if (truncated) "$pretty\n… (truncated)" else pretty
}
