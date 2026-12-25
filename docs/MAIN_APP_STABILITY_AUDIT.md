# Main App Stability & Optimization Audit

Status: lifecycle hardening implemented; final review correction included; latest code-head CI run #286 passed
Baseline: `main` at `873167e007b2e0a10f06af619b20f494e8b13645`
Work branch: `maturing/service-lifecycle-reliability-current-main` (PR #28)

This workstream targets host service and shared runtime reliability. Overlay window ownership/rendering remains isolated in PR #27; Edge Bar and Music feature implementations remain separate.

## Confirmed changes

- `SystemEventMonitor` now guards duplicate start/stop calls and uses a single cancellable delayed network-loss check, removed on network recovery and shutdown.
- `MediaTracker` serializes controller-map and listener operations on the main looper. A lifecycle generation invalidates callbacks from earlier starts, including queued session-destruction and lyrics callbacks.
- `ModuleRegistry` now uses a bounded two-worker executor with a bounded queue for module description calls, cancels per-connection description tasks, rejects stale connection/Binder callbacks, and cancels delayed package rescans during stop. Queue saturation triggers three delayed retries (500 ms, 1 s and 2 s); if the queue remains full, the failure is logged and the live module is still attached so it is not left inert.
- Added `MediaTrackerLifecycleGateTest` coverage for duplicate start, idempotent stop, stale-generation rejection and restart behavior.
- Added `ModuleConnectionGate` to make package-to-connection ownership explicit. `ModuleRegistry` now uses the same identity gate before accepting service callbacks, Binder-host callbacks and asynchronous `describe()` completions; disconnect invalidates only the exact connection being torn down.
- Added `ModuleConnectionGateTest` coverage for replacement, late description completion, stop/restart invalidation, stale disconnects and registry-wide clearing.
- A final-review race was fixed: launcher-visibility description refreshes now coalesce per connection and cannot cancel an in-flight initial description task before `module.attach()` runs. The initial-attach requirement survives bounded retries and is cleared on connection cancellation.

## Queue saturation policy

- Initial module description and launcher-visibility refreshes share the bounded executor.
- Rejected submissions are retried on the main handler with bounded backoff; retry callbacks are cancelled when the connection disconnects or is replaced.
- After the retry budget is exhausted, the registry logs the affected package. Initial connection still proceeds to `attach()` and publishes the available module state; description-derived tools may remain unavailable until a later refresh/reconnect.

## Deferred validation and future optimization (outside this source-audit phase)

1. Android/Robolectric integration coverage for real ServiceConnection and Binder callback ordering remains a follow-on because the current JVM gate tests do not instantiate Android services or Binder transport.
2. Physical validation of service startup, reconnect and process recreation remains in the next-version device-testing workstream.
3. A separate performance pass may examine main-thread and memory behavior (bitmap handling, package scans, handler work and view rebuilding) before proposing targeted optimization.
4. Any performance, memory or battery improvement must be measured; the present changes are lifecycle/resource-safety hardening, not measured performance gains.

These are explicitly deferred runtime/measurement tasks, not unreviewed source changes or blockers to completing this source-audit phase.

## Cross-workstream review (2026-12-25)

- Service ownership remains isolated in this PR: `MediaTracker`, `SystemEventMonitor` and `ModuleRegistry` own their respective listeners, callbacks and module connections.
- Overlay window ownership remains isolated in PR #27; this review found no intentional cross-PR ownership transfer or shared mutable lifecycle controller.
- Review of PR #27 found and fixed overlay-only correctness gaps: orphaned touch-window cleanup after partial detach; independent touch-window input routing and a genuinely touchable drawing-window fallback; preservation of focusability while retrying; and retained ownership when cleanup after a partial add also fails. These do not change the service lifecycle implementation in this PR.
- Android service/Binder integration and physical process-recreation testing remain deferred; the identity-gate tests do not replace those runtime checks.

## Validation

- Latest code-head Android CI run #51800230212 (run #286): **workflow success**. Build, unit tests, lint, documentation validation and screenshot verification steps completed successfully, including the final-review description-task coalescing correction.
- The screenshot-diff artifact was inspected for all three reported captures (`app-03-settings`, `app-09-settings-dark`, `app-11-settings-switch`). The reference images omit the existing **Hardware keys** Settings row, while the current screenshots include it. This shifts subsequent Settings content and accounts for the highlighted differences; the mismatch is baseline drift, not a visual change introduced by this service-lifecycle workstream.
- Screenshot verification's configured difference warning is non-blocking. References were not re-recorded because the discrepancy is unrelated to service lifecycle behavior; baseline refresh should be handled separately against the current main UI.
- Production signing and signed-APK steps were skipped in this pull-request run.
- CI does not replace device testing.
- Physical-device testing remains deferred to the next version.
- No merge or production release is authorized by this audit.
