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
        // Redaction is configured Swift-side (avoids Kotlin vararg interop); the adapter
        // already redacts authorization / cookie / set-cookie by default.
        DebugKitCapture.redactedHeaders = ["authorization", "cookie", "set-cookie"]
        DebugKitCapture.install()
        DebugKitWebViewer.start()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .debugKitShakeToPresent()
        }
    }
}
