package com.klarity.debugkit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrackingTest {

    @Test
    fun trackScreenUpdatesCurrentScreen() {
        DebugKit.trackScreen("Home")
        assertEquals("Home", DebugKit.currentScreen)
        DebugKit.trackScreen("Detail")
        assertEquals("Detail", DebugKit.currentScreen)
    }

    @Test
    fun recordCrashAttachesBreadcrumbsFromStoreTail() {
        DebugKit.store.clear()
        DebugKit.store.record(LogEvent(id = "bc-1", timestamp = 1, message = "opened app"))
        DebugKit.store.record(
            NavigationEvent(id = "bc-2", timestamp = 2, screen = "Checkout", previousScreen = "Cart")
        )
        DebugKit.recordCrash(
            DebugCrashReporter.crashEvent(IllegalStateException("boom"))
        )

        val last = DebugKit.store.snapshot().last()
        assertTrue(last is CrashEvent)
        assertEquals(2, last.breadcrumbs.size)
        assertTrue(last.breadcrumbs[0].contains("opened app"))
        assertTrue(last.breadcrumbs[1].contains("Checkout"))
    }

    @Test
    fun breadcrumbSummariesAreOneLinePerEventKind() {
        val http = HttpEvent(
            id = "h", timestamp = 0, method = "GET", url = "https://x/y",
            statusCode = 200, durationMs = 12,
        )
        assertEquals("HTTP GET https://x/y -> 200 (12ms)", http.breadcrumbSummary())

        val action = ActionEvent(id = "a", timestamp = 0, name = "tap_sync", screen = "Home")
        assertEquals("ACTION tap_sync @ Home", action.breadcrumbSummary())

        val nav = NavigationEvent(id = "n", timestamp = 0, screen = "Detail")
        assertEquals("NAV -> Detail", nav.breadcrumbSummary())
    }
}
