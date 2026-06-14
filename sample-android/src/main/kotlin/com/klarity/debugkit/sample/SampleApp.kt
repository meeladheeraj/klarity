package com.klarity.debugkit.sample

import android.app.Application
import com.klarity.debugkit.core.DebugKit
import com.klarity.debugkit.server.startDebugServer
import com.klarity.debugkit.ui.DebugKitShake

/**
 * App startup — the four lines you'd add to a real app:
 *  1. install()              — start piping captured events into the store
 *  2. redactHeaders(...)      — never log secrets
 *  3. enablePersistence(...)  — logs/crashes survive a process restart
 *  4. DebugKitShake.start(..) — shake the device to open the overlay
 *  + startDebugServer(...)    — open http://<device-ip>:8080 in any browser on the same Wi-Fi
 */
class SampleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DebugKit.install()
        DebugKit.redactHeaders("Authorization")
        DebugKit.enablePersistence(filesDir.path)
        DebugKitShake.start(this)
        startDebugServer(DebugKit.store)
    }
}
