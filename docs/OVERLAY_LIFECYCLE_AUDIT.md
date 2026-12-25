# Overlay Lifecycle & Rendering Audit

Status: lifecycle hardening and focused policy tests implemented; current-head CI passed
Baseline: `main` at `873167e007b2e0a10f06af619b20f494e8b13645`
Work branch: `maturing/overlay-lifecycle-rendering` (PR #27)

This is separate from Service Lifecycle & Reliability (PR #28). It owns overlay window attachment, rendering, animation, touch-window and recovery behavior.

## Source ownership

- `IslandAccessibilityService` owns the `IslandOverlay` instance and responds to service connection, configuration changes and destruction.
- `IslandOverlay` owns the accessibility overlay windows, root/touch views, WindowManager add/remove operations, animation instances, handler callbacks, ticker and collapse timers.
- Existing two-window touch forwarding, accessibility overlay window types, layout flags, content binding and interaction behavior must be preserved.

## Confirmed findings and changes

- Child views are added only when they have no parent, preventing duplicate-parent failures when attachment is retried.
- The periodic ticker exits when detached or when no ticker callbacks remain, and iterates over a snapshot to tolerate callback-list mutation.
- Detachment clears ticker work, pending handler messages, input focus, property animators and view-owned animations before removing owned windows. Window ownership is released only after successful removal; failed removals remain tracked so a later detach can retry.
- Configuration changes retry attachment. If the drawing window survived but touch-window attachment failed, a later attach retries only the missing touch window.
- Touch-window fallback flags/listener state are restored before retry, while current touchability is preserved.

## Regression coverage

- `OverlayWindowPolicyTest` covers touch-window retry eligibility, fallback flag composition and touchability preservation.
- `OverlayAttachmentLifecycle` is now the production state owner for drawing/touch window attachment. Injected WindowManager operations allow `OverlayAttachmentLifecycleTest` to exercise partial add failures, cleanup, touch-window retry, touch-before-drawing removal, idempotent detach and failed-removal retry.
- These JVM tests validate the production lifecycle state machine with simulated add/remove operations; they do not instantiate Android's real WindowManager or prove vendor-specific behavior. Android lifecycle behavior still requires device validation.

## Validation

- Current-head Android CI run #51793294723: **workflow success**. Documentation validation and build/unit tests/lint passed.
- Screenshot comparison completed and emitted the configured non-blocking difference warning; this does not fail the workflow and is not evidence of an overlay lifecycle regression.
- Production signing and signed-APK steps were skipped in this pull-request run.
- CI does not replace device testing.
- Physical-device testing remains deferred to the next version.

## Guardrails

- Service startup/reconnection ownership belongs to PR #28.
- Do not redesign the overlay or change visual/gesture behavior without a demonstrated defect.
- Do not claim rendering/performance gains without measurements.
- Keep this PR separate and unmerged until explicitly authorized.
