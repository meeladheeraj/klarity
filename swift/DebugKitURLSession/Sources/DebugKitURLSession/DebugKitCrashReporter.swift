import Foundation
import CrashReporter
import DebugKit

/// Native iOS crash capture — the part the Kotlin crash hook can't do.
///
/// The Kotlin `setUnhandledExceptionHook` only sees uncaught *Kotlin* exceptions. Real iOS
/// crashes are POSIX signals / Mach exceptions (bad access, force-unwrapping nil, `fatalError`)
/// and uncaught `NSException`s. Those can't be reported in-process — at crash time the process
/// is in an undefined state, so only async-signal-safe work is allowed. PLCrashReporter does
/// that low-level work correctly: it writes a minimal report to disk at crash time, and on the
/// NEXT launch we read it, turn it into a `CrashEvent`, and record it into `DebugKit.store`.
///
/// Call `DebugKitCrashReporter.install()` once at launch, as early as possible.
///
/// > Note: with the Xcode debugger attached, the debugger intercepts signals first, so crashes
/// > won't be captured. Test by running without the debugger (launch from the home screen).
public enum DebugKitCrashReporter {

    public static func install() {
        // Mach exception handling isn't supported on the iOS simulator — use the BSD signal
        // handler there, and the more thorough Mach handler on real devices.
        #if targetEnvironment(simulator)
        let handlerType: PLCrashReporterSignalHandlerType = .BSD
        #else
        let handlerType: PLCrashReporterSignalHandlerType = .mach
        #endif
        let config = PLCrashReporterConfig(signalHandlerType: handlerType, symbolicationStrategy: .all)
        guard let reporter = PLCrashReporter(configuration: config) else { return }

        // 1. A crash from the PREVIOUS run is waiting on disk — surface it before re-arming.
        if reporter.hasPendingCrashReport() {
            processPendingReport(reporter)
        }
        reporter.purgePendingCrashReport()

        // 2. Arm the handlers for THIS run.
        do {
            try reporter.enableAndReturnError()
        } catch {
            NSLog("DebugKit: PLCrashReporter enable failed: \(error.localizedDescription)")
        }
    }

    private static func processPendingReport(_ reporter: PLCrashReporter) {
        guard let data = try? reporter.loadPendingCrashReportDataAndReturnError(),
              let report = try? PLCrashReport(data: data) else { return }

        let stackTrace = PLCrashReportTextFormatter.stringValue(for: report, with: PLCrashReportTextFormatiOS)
            ?? "(crash report could not be formatted)"

        let errorType: String
        let message: String?
        if report.hasExceptionInfo, let info = report.exceptionInfo {
            errorType = info.exceptionName ?? "NSException"
            message = info.exceptionReason
        } else if let signal = report.signalInfo {
            errorType = signal.name ?? "signal"
            message = "Signal \(signal.name ?? "?") (code \(signal.code ?? "?"))"
        } else {
            errorType = "crash"
            message = nil
        }

        let timestampMs = Int64((report.systemInfo?.timestamp ?? Date()).timeIntervalSince1970 * 1000)

        let event = CrashEvent(
            id: UUID().uuidString,
            timestamp: timestampMs,
            errorType: errorType,
            message: message,
            stackTrace: stackTrace
        )
        DebugKit.shared.store.record(event: event)
        NotificationCenter.default.post(name: .debugKitDidRecord, object: nil)
    }
}
