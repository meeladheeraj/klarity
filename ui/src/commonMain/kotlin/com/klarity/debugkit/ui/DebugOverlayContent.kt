package com.klarity.debugkit.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.klarity.debugkit.core.DebugEvent
import com.klarity.debugkit.ui.rows.EventRow

/**
 * The pure, stateless overlay UI: given the data and the current selection, render it.
 * Holds no state of its own — easy to preview and reason about. State lives in [DebugOverlay].
 *
 * When [onClose] is provided, a Close button is shown in the header. It lives INSIDE the
 * overlay's column (not as a floating sibling), so its tap target is unambiguous.
 */
@Composable
internal fun DebugOverlayContent(
    events: List<DebugEvent>,
    selectedId: String?,
    onToggle: (String) -> Unit,
    onClose: (() -> Unit)? = null,
) {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            // statusBarsPadding so the header (and the Close button) sits BELOW the status bar —
            // otherwise the Close button overlaps the status-bar touch zone and the system eats
            // the tap, so onClick never fires (no-op on desktop, where insets are zero).
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Network · ${events.size}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (onClose != null) {
                        TextButton(onClick = onClose) { Text("Close") }
                    }
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(events, key = { it.id }) { event ->
                        EventRow(
                            event = event,
                            expanded = selectedId == event.id,
                            onClick = { onToggle(event.id) },
                        )
                    }
                }
            }
        }
    }
}
