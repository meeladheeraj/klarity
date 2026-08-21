# Roadmap

Tracks work **beyond v1**. v1 scope is the KMP toolkit per the project plan; see `README.md`.

## Phase 2 — Real crash reporting (committed)

Today's crash capture only catches **uncaught Kotlin exceptions** (JVM `Thread` handler / Kotlin/Native `setUnhandledExceptionHook`), and the store is **in-memory**, so:
- it does **not** catch Swift/Obj-C crashes, `fatalError`, or native signals — so it's effectively useless for a pure-Swift app (e.g. Track3d), and
- even when it fires, the event dies with the process unless a viewer received it live.

Phase 2 makes crash reporting actually useful:

1. **Native (Swift/Obj-C) crash capture** — in the `DebugKitURLSession` adapter:
   - `NSSetUncaughtExceptionHandler` for Obj-C `NSException`.
   - POSIX **signal handlers** (`SIGSEGV`, `SIGABRT`, `SIGILL`, `SIGBUS`, `SIGFPE`, `SIGTRAP`) for hard crashes.
   - Capture name, reason, and a (best-effort symbolicated) call stack into a `CrashEvent`.
   - Strong consideration: integrate a proven engine (PLCrashReporter / KSCrash) instead of hand-rolling async-signal-safe handlers — getting signal handling correct is genuinely hard.

2. **Persistence so crashes survive the process** — the prerequisite for any of the above to be viewable:
   - Write events (at minimum `CrashEvent`s) to disk on capture; reload on next launch so the overlay/viewer shows the last crash.
   - v1 deliberately skipped SQLDelight; Phase 2 adds a lightweight on-disk store (file/JSON append, or SQLDelight if querying grows).

> Net goal: a crash in Track3d (or any app) is captured, persisted, and visible in the overlay/web viewer on next launch — across Swift *and* Kotlin.

## Phase 3 — Tracking package (in progress)

Positions DebugKit as a package for **crash + network + user-activity** tracking.

Landed on `feature/tracking-package`:
- **User activity events** — `NavigationEvent` (`DebugKit.trackScreen`), `ActionEvent` with
  properties (`DebugKit.trackAction`), and `SessionEvent` (session id, OS/device, `setUser`)
  interleaved into the same timeline, rendered in the overlay and web viewer.
- **Crash breadcrumbs** — a crash captures the last events (screens, actions, HTTP) as
  one-line breadcrumbs, and is recorded straight into the store + **synchronously flushed**
  to disk, so it survives the process dying instantly.
- **Network** — response bodies captured via `call.save()` (no longer consumes the stream);
  JSON body-field redaction (`DebugKit.redactBodyFields("password", "token")`).
- **Hardening** — thread-safe event ids; web-viewer `host`/`token` options; CI (JVM tests +
  core/noop parity).

Still open in Phase 3:
- Low-code hooks: Compose Navigation listener (Android) and a UIKit/SwiftUI page hook (iOS)
  so screens auto-emit without manual `trackScreen` calls.
- Surface the new event types in the Swift `DebugKitView` / FlyingFox viewer.
- End-to-end check that PLCrashReporter crashes flow into persistence on next launch.
- Release-build guard for the `server` module (today it's convention only).

## Other beyond-v1 backlog

- ~~**Android in-app web server**~~ — done (`startDebugServer` runs in-app on Android).
- ~~**Compose Multiplatform overlay on Android/iOS**~~ — done (shake-to-open on Android,
  `debugOverlayViewController()` on iOS).
- ~~**Week 2/3 polish** — cURL export; web-viewer filter/search.~~ — done.
- **Ship** — ~~actual Maven Central upload~~ (v0.2.0 live); demo GIF; launch post.
