package com.klarity.debugkit.core

import okio.FileSystem

/**
 * The platform's real on-disk filesystem. okio exposes `FileSystem.SYSTEM` only per-platform
 * (it's not visible in pure commonMain — JS/wasm have no system FS), so we bridge it through
 * `expect`/`actual` like the other platform seams. Used by [DebugKit.enablePersistence].
 */
internal expect fun platformFileSystem(): FileSystem

/**
 * The current wall-clock time in milliseconds.
 *
 * `expect` declares a contract that *every* platform must satisfy with an `actual`.
 * Shared code (like the Ktor interceptor) calls this; the compiler guarantees each
 * platform supplies a real implementation. This is the seam between common and native.
 */
expect fun nowMillis(): Long

/**
 * Installs a process-wide handler that records uncaught exceptions as [CrashEvent]s.
 * Each platform hooks differently (JVM/Android: Thread handler; iOS: Kotlin/Native hook),
 * so this is `expect`/`actual`. Called by [DebugKit.install].
 */
expect fun installCrashHandler()

/** Static device/OS facts stamped onto the [SessionEvent] at install. */
data class PlatformInfo(
    val osName: String,
    val osVersion: String,
    val deviceModel: String,
)

/** OS name/version and device model, per platform. Used by [DebugKit.install]. */
expect fun platformInfo(): PlatformInfo

/**
 * A unique event id. The per-process counter alone is NOT enough: with persistence enabled,
 * a restart reloads events whose ids were `evt-0`, `evt-1`… while the counter resets to 0,
 * so freshly-captured events would collide with reloaded ones — which crashes the overlay's
 * `LazyColumn(key = { it.id })` ("Key evt-0 was already used"). Prefixing the current time
 * keeps ids unique across restarts; the atomic counter keeps them unique within a single
 * millisecond even across concurrent producers.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
private val eventCounter = kotlin.concurrent.atomics.AtomicLong(0L)

@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
fun nextEventId(): String = "evt-${nowMillis()}-${eventCounter.fetchAndAdd(1L)}"
