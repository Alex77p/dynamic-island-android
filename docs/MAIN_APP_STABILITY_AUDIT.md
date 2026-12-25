# Main App Stability & Optimization Audit

Status: lifecycle hardening implemented; regression coverage added; current-main CI pending  
Baseline: \`main\` at \`61c209cef1239f0a0ebf0d37aa4f1c1fa018dae6\` (Dynamic Island 2.4.4)  
Work branch: \`maturing/main-app-stability-optimization\`

This workstream is intentionally independent of Edge Bar feature work and Music Customization. It targets the host application and shared runtime only.

## Baseline review

Reviewed the host service, overlay lifecycle, module registry, media-session tracker, system event monitor, main Activity, and Edge Bar host integration.

### Confirmed lifecycle risks addressed

- \`SystemEventMonitor\` scheduled an anonymous delayed network-loss check. That work could still execute after \`stop()\`, and repeated \`start()\` calls could register the same receiver/callbacks more than once.
- The monitor now guards duplicate start/stop calls, uses one cancellable delayed network check, cancels it on network recovery, and removes it during shutdown.
- \`MediaTracker\` now serializes lifecycle/controller work on the main looper, prevents duplicate active-session listener registration, and invalidates callbacks from previous start generations.
- Session-destruction and asynchronous lyrics callbacks verify that their generation is still active; stale controller callbacks cannot remove or publish over a newer session.
- A focused lifecycle-gate test suite covers duplicate start, idempotent stop, stale-generation rejection, and restart behavior.
- These are lifecycle/resource-safety corrections, not claims of measured performance improvement.

### Areas requiring continued audit

1. **Module connection concurrency:** \`ModuleRegistry.Conn\` still uses unmanaged worker threads for module description calls. Results are checked against the current connection, but worker execution should have bounded ownership and cancellation.
3. **Service startup/teardown:** verify reconnection and repeated lifecycle callbacks cannot leave duplicate collectors, monitors, or windows.
4. **Overlay rendering:** preserve existing signature-based refresh suppression, ticker cancellation, animator cleanup, and two-window touch forwarding while checking attachment failure/recovery paths.
5. **Main-thread and memory behavior:** inspect bitmap handling, repeated package scans, handler work, and expensive view rebuilding before proposing optimizations.

## Verification policy

- Every behavior change must have focused regression coverage where the architecture permits it.
- Existing lifecycle-gate tests cover duplicate start, idempotent stop, stale-generation rejection and restart.
- CI build, unit tests, lint and documentation checks are required for this current-main revision.
- Performance changes require before/after measurements; do not claim speed, memory, or battery gains from code inspection alone.
- Physical-device testing remains separate from CI and must be reported as pending until performed.
- No unrelated Edge Bar or Music Customization files are included in this workstream.
- No merge or production release is authorized by this audit.
