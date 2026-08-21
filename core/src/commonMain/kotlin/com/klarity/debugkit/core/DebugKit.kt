package com.klarity.debugkit.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * The public entry point of the toolkit (the start of the plan's `DebugKit.install()` API).
 *
 * It owns the [store] and, on [install], starts a long-lived collector that pipes every
 * event from the [DebugBus] into the store. Producers stay decoupled — they emit to the
 * bus; DebugKit is the one place that knows both the bus and the store.
 *
 * IMPORTANT: call [install] once at app startup, BEFORE any requests. The bus has
 * `replay = 0`, so the store only captures events emitted after its collector subscribes.
 */
object DebugKit {

    val store = EventStore()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var installed = false

    // --- session identity ----------------------------------------------------
    /** Unique id for this app run; stamped on the [SessionEvent] emitted at [install]. */
    var sessionId: String = ""
        private set

    private var userId: String? = null

    /**
     * Attach a user id to the session (e.g. after login). Call any time — before [install]
     * it's stamped on the session event; after, a fresh [SessionEvent] is recorded so the
     * timeline shows exactly when identity changed.
     */
    fun setUser(id: String?) {
        userId = id
        if (installed) store.record(sessionEvent())
    }

    private fun sessionEvent(): SessionEvent {
        val info = platformInfo()
        return SessionEvent(
            id = nextEventId(),
            timestamp = nowMillis(),
            sessionId = sessionId,
            osName = info.osName,
            osVersion = info.osVersion,
            deviceModel = info.deviceModel,
            userId = userId,
        )
    }

    // --- user activity (screens + actions) ----------------------------------
    /** The most recent screen reported via [trackScreen]; stamped on [ActionEvent]s. */
    var currentScreen: String? = null
        private set

    /**
     * Record a screen/page change. Call from your navigation layer (a Compose Navigation
     * listener, a `UIViewController` hook, or by hand) — the timeline then shows every
     * HTTP call, action, and crash in the context of the screen the user was on.
     */
    fun trackScreen(name: String) {
        val previous = currentScreen
        currentScreen = name
        DebugBus.tryEmit(
            NavigationEvent(
                id = nextEventId(),
                timestamp = nowMillis(),
                screen = name,
                previousScreen = previous,
            )
        )
    }

    /**
     * Record an explicit user action or app outcome with optional structured properties:
     * `DebugKit.trackAction("sync_completed", mapOf("assets" to "47", "failures" to "2"))`.
     */
    fun trackAction(name: String, properties: Map<String, String> = emptyMap()) {
        DebugBus.tryEmit(
            ActionEvent(
                id = nextEventId(),
                timestamp = nowMillis(),
                name = name,
                properties = properties,
                screen = currentScreen,
            )
        )
    }

    // --- redaction (principle #5) -------------------------------------------
    // Header names whose values must never be logged. Stored lowercased so the
    // match is case-insensitive (HTTP header names are case-insensitive).
    private val redactedHeaders = mutableSetOf<String>()

    /** Register header names to redact, e.g. `DebugKit.redactHeaders("Authorization", "Cookie")`. */
    fun redactHeaders(vararg names: String) {
        redactedHeaders += names.map { it.lowercase() }
    }

    /** True if a header with this name should have its value hidden. */
    fun isHeaderRedacted(name: String): Boolean = name.lowercase() in redactedHeaders

    // JSON field names whose values are masked inside captured request/response bodies.
    private val redactedBodyFields = mutableSetOf<String>()

    /** Register JSON body fields to mask, e.g. `DebugKit.redactBodyFields("password", "token")`. */
    fun redactBodyFields(vararg names: String) {
        redactedBodyFields += names.map { it.lowercase() }
    }

    /** True if a JSON body field with this name should have its value masked. */
    fun isBodyFieldRedacted(name: String): Boolean = name.lowercase() in redactedBodyFields

    // --- bounded bodies (principle #4) --------------------------------------
    /**
     * Bodies longer than this (in chars) are truncated before storing.
     * Defaults to [Int.MAX_VALUE] — i.e. keep the ENTIRE body, never truncate.
     * Set a positive limit (e.g. 250_000) if you need to bound memory later.
     */
    var maxBodyChars: Int = Int.MAX_VALUE

    fun install() {
        if (installed) return
        installed = true
        sessionId = "ses-${nowMillis()}"
        installCrashHandler() // record uncaught exceptions as CrashEvents
        // Recorded directly (not via the bus) so it can't race the collector subscribing below.
        store.record(sessionEvent())
        scope.launch {
            DebugBus.events.collect { event ->
                store.record(event)
            }
        }
    }

    // --- crash path (bypasses the bus so nothing is lost) --------------------
    /** How many trailing events become [CrashEvent.breadcrumbs]. */
    private const val BREADCRUMB_COUNT = 15

    /**
     * Record a crash *synchronously*: attach breadcrumbs from the store's current tail,
     * put the event straight into the store (skipping the async bus, whose collector may
     * never run again), and — if persistence is enabled — write the store to disk NOW,
     * so the crash survives the process dying on the next instruction.
     */
    internal fun recordCrash(event: CrashEvent) {
        val trail = store.snapshot().takeLast(BREADCRUMB_COUNT).map { it.breadcrumbSummary() }
        store.record(event.copy(breadcrumbs = trail))
        flushSync()
    }

    // --- persistence (survive process restart; roadmap Phase 2) -------------
    private var persistFs: FileSystem? = null
    private var persistFile: Path? = null

    /**
     * Persist captured events to `<directory>/debugkit-events.json`: loads any saved events on
     * call, then writes the store to disk on every change. So logs/crashes survive a restart
     * (the overlay/viewer shows the last run on next launch). Crashes additionally get a
     * synchronous flush from [recordCrash], so even an instantly-dying process keeps its
     * last crash event.
     *
     * Pass an app-writable directory — e.g. Android `context.filesDir.path`, iOS the Documents
     * dir.
     */
    fun enablePersistence(directory: String) {
        val fs = platformFileSystem()
        val file = directory.toPath() / "debugkit-events.json"
        persistFs = fs
        persistFile = file
        // distinctBy id: a file written by an older build (pre-unique-id fix) may contain
        // duplicate ids, which would crash the overlay's keyed LazyColumn. Self-heal on load.
        loadEvents(fs, file).distinctBy { it.id }.forEach { store.record(it) }
        scope.launch {
            store.events.collect { events ->
                runCatching { persistEvents(fs, file, events) }
            }
        }
    }

    /** Write the store to disk immediately on the calling thread (no-op without persistence). */
    private fun flushSync() {
        val fs = persistFs ?: return
        val file = persistFile ?: return
        runCatching { persistEvents(fs, file, store.snapshot()) }
    }
}

/** A one-line, redaction-safe summary of an event, used for crash breadcrumbs. */
internal fun DebugEvent.breadcrumbSummary(): String = when (this) {
    is HttpEvent -> "HTTP $method $url -> ${statusCode ?: "?"} (${durationMs}ms)"
    is LogEvent -> "LOG [$level] $message"
    is NavigationEvent -> "NAV -> $screen"
    is ActionEvent -> "ACTION $name" + (screen?.let { " @ $it" } ?: "")
    is SessionEvent -> "SESSION $sessionId ($osName $osVersion)"
    is CrashEvent -> "CRASH $errorType"
}
