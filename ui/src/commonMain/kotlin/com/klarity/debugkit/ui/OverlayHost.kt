package com.klarity.debugkit.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.klarity.debugkit.core.DebugKit
import com.klarity.debugkit.core.EventStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cross-platform visibility switch for the overlay. Every "open" gesture — the Android shake,
 * an iOS shake, a debug-menu button — funnels through here; [DebugOverlayHost] observes it.
 *
 * It's a [StateFlow] so the host recomposes when visibility changes, and so the switch can be
 * driven from any thread (a sensor callback) without touching Compose state directly.
 */
object DebugOverlayVisibility {
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()
    fun open() { _visible.value = true }
    fun close() { _visible.value = false }
    fun toggle() { _visible.value = !_visible.value }
}

/** Open the in-app debugger overlay (e.g. from a debug-menu button). */
fun openDebugger() = DebugOverlayVisibility.open()

/** Close the overlay. */
fun closeDebugger() = DebugOverlayVisibility.close()

/** Toggle the overlay — what the shake gesture calls. */
fun toggleDebugger() = DebugOverlayVisibility.toggle()

/**
 * Wrap your app's root composable in this to get a shake-/call-to-open debugger overlay that
 * draws on top of everything when [DebugOverlayVisibility] is open:
 *
 * ```
 * setContent { DebugOverlayHost { MyApp() } }
 * ```
 *
 * The overlay only mounts while visible (no cost when closed). A floating "Close" button
 * dismisses it; [closeDebugger] does the same programmatically.
 */
@Composable
fun DebugOverlayHost(
    store: EventStore = DebugKit.store,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        content()
        val visible by DebugOverlayVisibility.visible.collectAsState()
        if (visible) {
            DebugOverlay(store)
            FilledTonalButton(
                onClick = { closeDebugger() },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) { Text("Close") }
        }
    }
}
