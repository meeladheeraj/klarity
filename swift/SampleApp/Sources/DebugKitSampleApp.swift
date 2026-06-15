import SwiftUI
import DebugKit
import DebugKitURLSession

/// The whole iOS integration:
///   • DebugKitDebugKit.shared.install()  — wire the event bus into the store (logs/crashes)
///   • DebugKitCapture.install()           — intercept every URLSession.shared request
///   • DebugKitWebViewer.start()           — serve the live viewer at http://<device-ip>:8080
///   • .debugKitShakeToPresent()           — shake the device to present the in-app log
@main
struct DebugKitSampleApp: App {
    init() {
        DebugKit.shared.install()
        DebugKitCrashReporter.install()   // arm native crash capture + surface any prior crash
        // Redaction is configured Swift-side (avoids Kotlin vararg interop); the adapter
        // already redacts authorization / cookie / set-cookie by default.
        DebugKitCapture.redactedHeaders = ["authorization", "cookie", "set-cookie"]
        DebugKitCapture.install()
        DebugKitWebViewer.start()

        // Test hook for headless verification:
        //   xcrun simctl launch --terminate-running-process <dev> <bundle> \
        //     --command-line-arguments ... or set env DEBUGKIT_CRASH_ON_LAUNCH=1
        // The app crashes ~1s after launch; relaunch normally to see the captured CrashEvent.
        if ProcessInfo.processInfo.environment["DEBUGKIT_CRASH_ON_LAUNCH"] != nil {
            DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
                fatalError("Intentional crash for DebugKit verification")
            }
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .debugKitShakeToPresent()
        }
    }
}
