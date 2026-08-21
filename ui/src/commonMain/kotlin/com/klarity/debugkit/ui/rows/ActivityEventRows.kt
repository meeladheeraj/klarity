package com.klarity.debugkit.ui.rows

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.klarity.debugkit.core.ActionEvent
import com.klarity.debugkit.core.NavigationEvent
import com.klarity.debugkit.core.SessionEvent

/** A screen change: `previous → current`. */
@Composable
internal fun NavigationEventRow(event: NavigationEvent) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("NAV", color = Color(0xFF1565C0), fontWeight = FontWeight.Bold)
        val from = event.previousScreen?.let { "$it → " } ?: ""
        Text("  $from", maxLines = 1)
        Text(event.screen, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** A user action / outcome with its properties on the second line. */
@Composable
internal fun ActionEventRow(event: ActionEvent) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row {
            Text("ACT", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
            Text("  ${event.name}", fontWeight = FontWeight.SemiBold, maxLines = 1)
            event.screen?.let { Text("  @ $it", color = Color.Gray, maxLines = 1) }
        }
        if (event.properties.isNotEmpty()) {
            Text(
                event.properties.entries.joinToString("  ") { (k, v) -> "$k=$v" },
                color = Color.Gray,
                maxLines = 2,
            )
        }
    }
}

/** The start-of-run divider: session id + device/OS (+ user once identified). */
@Composable
internal fun SessionEventRow(event: SessionEvent) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        HorizontalDivider()
        val user = event.userId?.let { " · user $it" } ?: ""
        Text(
            "▶ ${event.sessionId} · ${event.osName} ${event.osVersion} · ${event.deviceModel}$user",
            color = Color.Gray,
            maxLines = 1,
        )
    }
}
