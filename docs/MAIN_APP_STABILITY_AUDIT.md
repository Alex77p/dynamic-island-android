# Main App Stability & Optimization Audit

Status: in progress  
Baseline: `main` at `61c209cef1239f0a0ebf0d37aa4f1c1fa018dae6` (Dynamic Island 2.4.4)  
Work branch: `maturing/main-app-stability-optimization`

This workstream is intentionally independent of Edge Bar feature work and Music Customization. It targets the host application and shared runtime only.

## Baseline review

Reviewed the host service, overlay lifecycle, module registry, media-session tracker, system event monitor, main Activity, and Edge Bar host integration.

### Confirmed lifecycle risk addressed

- `SystemEventMonitor` scheduled an anonymous delayed network-loss check. That work could still execute after `stop()`, and repeated `start()` calls could register the same receiver/callbacks more than once.
- The monitor now guards duplicate start/stop calls, uses one cancellable delayed network check, cancels it on network recovery, and removes it during shutdown.
- This is a lifecycle/resource-safety correction, not a claim of measured performance improvement.

### Areas requiring continued audit

1. **Module connection concurrency:** `ModuleRegistry.Conn` uses unmanaged worker threads for module description calls. Results should be checked against the current connection before mutating registry state, and worker execution should have bounded ownership.
2. **Media session lifecycle:** `MediaTracker` should be checked for duplicate listener registration and callbacks queued across shutdown/restart.
3. **Service startup/teardown:** verify reconnection and repeated lifecycle callbacks cannot leave duplicate collectors, monitors, or windows.
4. **Overlay rendering:** preserve existing signature-based refresh suppression, ticker cancellation, animator cleanup, and two-window touch forwarding while checking attachment failure/recovery paths.
5. **Main-thread and memory behavior:** inspect bitmap handling, repeated package scans, handler work, and expensive view rebuilding before proposing optimizations.

## Verification policy

- Every behavior change must have focused regression coverage where the architecture permits it.
- CI build, unit tests, lint, and documentation checks are required for each PR revision.
- Performance changes require before/after measurements; do not claim speed, memory, or battery gains from code inspection alone.
- Physical-device testing remains separate from CI and must be reported as pending until performed.
- No unrelated Edge Bar or Music Customization files are included in this workstream.
- No merge or production release is authorized by this audit.
