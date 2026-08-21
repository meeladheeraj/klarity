package com.klarity.debugkit.core

import okio.FileSystem

/** Android's answer to the `expect fun nowMillis()` contract — the third `actual`. */
actual fun nowMillis(): Long = System.currentTimeMillis()

internal actual fun platformFileSystem(): FileSystem = FileSystem.SYSTEM

actual fun platformInfo(): PlatformInfo = PlatformInfo(
    osName = "Android",
    osVersion = android.os.Build.VERSION.RELEASE ?: "unknown",
    deviceModel = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
)

actual fun installCrashHandler() {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        DebugCrashReporter.report(throwable)
        previous?.uncaughtException(thread, throwable)
    }
}
