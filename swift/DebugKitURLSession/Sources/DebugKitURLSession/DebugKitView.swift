import SwiftUI
import Foundation
import DebugKit

/// A drop-in SwiftUI screen that shows captured network events live — the iOS counterpart
/// of the Compose overlay. Present it from a debug menu, a shake gesture, or a tab.
///
/// ```swift
/// .sheet(isPresented: $showDebug) { DebugKitView() }
/// ```
///
/// It refreshes whenever `DebugKitCapture` records (via `.debugKitDidRecord`).
public struct DebugKitView: View {

    @State private var events: [DebugEvent] = []
    @State private var expandedId: String?
    @State private var detailTab = 0   // 0 Request · 1 Headers · 2 Body · 3 cURL

    public init() {}

    public var body: some View {
        NavigationView {
            List {
                ForEach(events.reversed(), id: \.id) { event in   // newest first
                    if let http = event as? HttpEvent {
                        httpRow(http)
                    } else if let crash = event as? CrashEvent {
                        crashRow(crash)
                    } else if let log = event as? LogEvent {
                        Text("LOG  \(log.message)")
                            .font(.system(.footnote, design: .monospaced))
                    }
                }
            }
            .listStyle(.plain)
            .navigationTitle("Network · \(events.count)")
            .toolbar {
                Button("Clear") {
                    DebugKit.shared.store.clear()
                    reload()
                }
            }
        }
        .onAppear(perform: reload)
        .onReceive(NotificationCenter.default.publisher(for: .debugKitDidRecord)) { _ in
            reload()
        }
    }

    @ViewBuilder
    private func httpRow(_ http: HttpEvent) -> some View {
        let isOpen = expandedId == http.id
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                Text(http.statusCode.map { "\($0.intValue)" } ?? "—")
                    .foregroundColor(statusColor(http.statusCode?.intValue))
                    .fontWeight(.bold)
                    .frame(width: 40, alignment: .leading)
                Text(http.method)
                    .fontWeight(.semibold)
                    .frame(width: 52, alignment: .leading)
                Text(http.url)
                    .font(.footnote)
                    .lineLimit(1)
                    .truncationMode(.middle)
                Spacer()
                Text("\(http.durationMs) ms")
                    .font(.caption)
                    .foregroundColor(.gray)
            }
            if isOpen {
                Picker("", selection: $detailTab) {
                    Text("Request").tag(0)
                    Text("Headers").tag(1)
                    Text("Body").tag(2)
                    Text("cURL").tag(3)
                }
                .pickerStyle(.segmented)
                .padding(.vertical, 4)

                switch detailTab {
                case 0:
                    detailBlock("Method", http.method)
                    detailBlock("URL", http.url)   // full URL, not truncated like the row
                    detailBlock("Status", http.statusCode.map { "\($0.intValue)" } ?? "(no response)")
                    detailBlock("Duration", "\(http.durationMs) ms")
                case 1:
                    detailBlock("Request headers", headerOrNone(http.requestHeaders))
                    detailBlock("Response headers", headerOrNone(http.responseHeaders))
                case 2:
                    detailBlock("Request body", bodyText(http.requestBody, http.requestBodyTruncated))
                    detailBlock("Response body", bodyText(http.responseBody, http.responseBodyTruncated))
                default:
                    detailBlock("cURL", curlText(http))
                }
            }
        }
        .padding(.vertical, 2)
        .contentShape(Rectangle())
        .onTapGesture {
            expandedId = isOpen ? nil : http.id
            detailTab = 0
        }
    }

    @ViewBuilder
    private func crashRow(_ crash: CrashEvent) -> some View {
        let isOpen = expandedId == crash.id
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .top, spacing: 8) {
                Text("CRASH")
                    .foregroundColor(.red)
                    .fontWeight(.bold)
                    .frame(width: 60, alignment: .leading)
                VStack(alignment: .leading, spacing: 2) {
                    Text(crash.errorType).fontWeight(.semibold)
                    if let message = crash.message, !message.isEmpty {
                        Text(message).font(.footnote).foregroundColor(.secondary)
                    }
                }
            }
            if isOpen {
                detailBlock("Stack trace", crash.stackTrace)
            }
        }
        .padding(.vertical, 2)
        .contentShape(Rectangle())
        .onTapGesture { expandedId = isOpen ? nil : crash.id }
    }

    private func detailBlock(_ title: String, _ body: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.caption).bold().foregroundColor(.secondary)
            Text(body)
                .font(.system(.caption2, design: .monospaced))
                .textSelection(.enabled)
        }
        .padding(.top, 4)
    }

    private func headerText(_ headers: [String: String]) -> String {
        headers.map { "\($0.key): \($0.value)" }.sorted().joined(separator: "\n")
    }

    private func headerOrNone(_ headers: [String: String]) -> String {
        let text = headerText(headers)
        return text.isEmpty ? "(none)" : text
    }

    /// Pretty-print a body if it's JSON, flag truncation. Mirrors the Compose/web viewer.
    private func bodyText(_ body: String?, _ truncated: Bool) -> String {
        guard let body, !body.isEmpty else { return "(none)" }
        let pretty = prettyJSON(body)
        return truncated ? pretty + "\n… (truncated)" : pretty
    }

    private func prettyJSON(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        // Only object/array payloads — a bare token would otherwise come back re-quoted.
        guard trimmed.hasPrefix("{") || trimmed.hasPrefix("["),
              let data = trimmed.data(using: .utf8),
              let object = try? JSONSerialization.jsonObject(with: data),
              let out = try? JSONSerialization.data(withJSONObject: object,
                                                    options: [.prettyPrinted, .sortedKeys]),
              let string = String(data: out, encoding: .utf8)
        else { return raw }
        return string
    }

    /// A copy-pasteable curl command, mirroring Kotlin's HttpEvent.toCurl().
    private func curlText(_ http: HttpEvent) -> String {
        var s = "curl -X \(http.method)"
        for key in http.requestHeaders.keys.sorted() {
            s += " \\\n  -H '\(key): \(http.requestHeaders[key] ?? "")'"
        }
        if let body = http.requestBody, !body.isEmpty {
            s += " \\\n  --data '\(body)'"
        }
        s += " \\\n  '\(http.url)'"
        return s
    }

    private func statusColor(_ code: Int?) -> Color {
        guard let code else { return .gray }
        switch code {
        case ..<300: return .green
        case ..<400: return .blue
        case ..<500: return .orange
        default: return .red
        }
    }

    private func reload() {
        // store.record can fire off the main thread (URLProtocol delegate queue) — hop to main.
        DispatchQueue.main.async {
            events = DebugKit.shared.store.snapshot()
        }
    }
}
