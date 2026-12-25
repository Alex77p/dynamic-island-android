# Overlay Lifecycle & Rendering Audit

Status: in progress
Baseline: `main` at `873167e007b2e0a10f06af619b20f494e8b13645`

This is a separate, parallel workstream from Service Lifecycle & Reliability (PR #26). It owns overlay window attachment, rendering, animation, touch-window and recovery behavior.

## Initial source map

- `IslandAccessibilityService` owns the `IslandOverlay` instance and responds to service connection, configuration changes and destruction.
- `IslandOverlay` owns the accessibility overlay windows, root/touch views, WindowManager add/remove operations, animation instances, handler callbacks, ticker and collapse timers.
- Existing two-window touch forwarding, accessibility overlay window types, layout flags, content binding and interaction behavior must be preserved.

## Audit targets

1. **Attachment state:** verify root and touch windows attach transactionally; handle partial addView failures without leaving inconsistent flags or orphaned windows.
2. **Detachment:** make cleanup idempotent; remove every attached window safely and cancel callbacks/animators/tickers.
3. **Recovery:** verify reattachment after configuration changes, service reconnection and transient WindowManager failures.
4. **Rendering lifecycle:** ensure animators and periodic updates run only while their views are attached/visible and are cancelled on teardown.
5. **Touch/input:** preserve touch forwarding, focus/IME behavior, accessibility timeout handling and gesture semantics.
6. **Memory:** inspect view/content replacement and bitmap references for retained Activity/Service contexts or stale view trees.
7. **Regression coverage:** add focused tests for attachment state transitions, partial failures, repeated detach/reattach and callback cancellation where the architecture permits.

## Guardrails

- Do not change service startup/reconnection ownership here; that belongs to PR #26.
- Do not redesign the overlay or change its visual/gesture behavior without a demonstrated defect.
- Prefer targeted lifecycle fixes and testable state transitions over broad refactors.
- Do not claim rendering/performance gains without measurements.
- Physical-device testing remains deferred to the next version.
- Keep this PR separate and unmerged until explicitly authorized.
