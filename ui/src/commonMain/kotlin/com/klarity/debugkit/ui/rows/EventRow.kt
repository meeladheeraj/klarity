package com.klarity.debugkit.ui.rows

import androidx.compose.runtime.Composable
import com.klarity.debugkit.core.ActionEvent
import com.klarity.debugkit.core.CrashEvent
import com.klarity.debugkit.core.DebugEvent
import com.klarity.debugkit.core.HttpEvent
import com.klarity.debugkit.core.LogEvent
import com.klarity.debugkit.core.NavigationEvent
import com.klarity.debugkit.core.SessionEvent

/**
 * Dispatches a [DebugEvent] to the right row composable. The exhaustive `when` over the
 * sealed type means adding a new event kind (e.g. CrashEvent) makes this fail to compile
 * until you add its row — the compiler keeps the UI honest.
 */
@Composable
internal fun EventRow(event: DebugEvent, expanded: Boolean, onClick: () -> Unit) {
    when (event) {
        is HttpEvent -> HttpEventRow(event, expanded, onClick)
        is LogEvent -> LogEventRow(event)
        is CrashEvent -> CrashEventRow(event, expanded, onClick)
        is NavigationEvent -> NavigationEventRow(event)
        is ActionEvent -> ActionEventRow(event)
        is SessionEvent -> SessionEventRow(event)
    }
}
