import SwiftUI
import DebugKit
import DebugKitURLSession

private let base = "https://jsonplaceholder.typicode.com"

/// A few buttons that generate URLSession traffic and a log line, so there's something to
/// inspect. Every request below goes through `URLSession.shared`, which `DebugKitCapture.install()`
/// intercepts automatically — no per-call code.
struct ContentView: View {
    @State private var showLog = false
    @State private var lastResult = "Tap a button to make a request."

    var body: some View {
        NavigationView {
            VStack(spacing: 16) {
                Text("Fire some traffic, then SHAKE the device (or tap Open log) to inspect it — "
                     + "or open the http://<device-ip>:8080 printed in the console on your laptop.")
                    .font(.footnote)
                    .foregroundColor(.secondary)
                    .multilineTextAlignment(.center)

                Button("GET /posts/1") { Task { await get("\(base)/posts/1") } }
                Button("POST /posts (with body)") { Task { await postPost() } }
                Button("GET /nope (404)") { Task { await get("\(base)/nope") } }
                Button("Log a line") {
                    DebugLog.shared.i(message: "Manual log line from the iOS sample")
                    lastResult = "Logged a line"
                }
                Button("Open log") { showLog = true }

                Button("Force a crash") {
                    fatalError("Intentional crash from the sample app")
                }
                .tint(.red)

                Text("After a crash, relaunch the app (without the Xcode debugger) — the crash "
                     + "appears as a CRASH event in the log.")
                    .font(.caption2)
                    .foregroundColor(.secondary)

                Text(lastResult)
                    .font(.caption2)
                    .foregroundColor(.secondary)
                    .padding(.top)
                Spacer()
            }
            .padding()
            .navigationTitle("DebugKit Sample")
            .sheet(isPresented: $showLog) { DebugKitView() }
        }
        .navigationViewStyle(.stack)
    }

    private func get(_ urlString: String) async {
        guard let url = URL(string: urlString) else { return }
        do {
            let (data, response) = try await URLSession.shared.data(from: url)
            let code = (response as? HTTPURLResponse)?.statusCode ?? -1
            lastResult = "GET \(code) · \(data.count) bytes"
        } catch {
            lastResult = "error: \(error.localizedDescription)"
        }
    }

    private func postPost() async {
        guard let url = URL(string: "\(base)/posts") else { return }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = #"{"title":"hello","body":"from debugkit","userId":1}"#.data(using: .utf8)
        do {
            let (data, response) = try await URLSession.shared.data(for: req)
            let code = (response as? HTTPURLResponse)?.statusCode ?? -1
            lastResult = "POST \(code) · \(data.count) bytes"
        } catch {
            lastResult = "error: \(error.localizedDescription)"
        }
    }
}
