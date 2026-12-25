# Main App Stability & Optimization Audit

Status: lifecycle hardening implemented; final review correction added for description-task coalescing; CI for the final-review correction pending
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
- Review of PR #27 found additional overlay-only correctness gaps and added targeted fixes/tests there: orphaned touch-window cleanup after partial detach; independent touch-window input routing and a genuinely touchable drawing-window fallback; preservation of focusability while retrying; and retained ownership when cleanup after a partial add also fails. These do not change the service lifecycle implementation in this PR.
- Android service/Binder integration and physical process-recreation testing remain deferred; the identity-gate tests do not replace those runtime checks.

## Validation

- Previous code-head Android CI run #51799269848 (run #283): **workflow success** for build, unit tests, lint, documentation validation and screenshot verification. Final review subsequently identified and corrected a race where a launcher-visibility description refresh could cancel the initial module-attach description task. The correction is commit `3e909c473b388fedcbed09599b63537ce1013e50`; CI for this updated head is pending.
- Screenshot comparison completed and emitted the configured non-blocking difference warning; this does not fail the workflow and is not evidence of a lifecycle regression.
- Production signing and signed-APK steps were skipped in this pull-request run.
- CI does not replace device testing.
- Physical-device testing remains deferred to the next version.
- No merge or production release is authorized by this audit.
