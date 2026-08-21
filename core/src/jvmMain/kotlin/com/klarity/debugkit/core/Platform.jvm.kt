package com.klarity.debugkit.core

import okio.FileSystem

/** JVM's answer to the `expect fun nowMillis()` contract. */
actual fun nowMillis(): Long = System.currentTimeMillis()

internal actual fun platformFileSystem(): FileSystem = FileSystem.SYSTEM

actual fun platformInfo(): PlatformInfo = PlatformInfo(
    osName = System.getProperty("os.name") ?: "JVM",
    osVersion = System.getProperty("os.version") ?: "unknown",
    deviceModel = "JVM",
)

actual fun installCrashHandler() {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        DebugCrashReporter.report(throwable)
        previous?.uncaughtException(thread, throwable) // preserve existing behaviour
    }
}
