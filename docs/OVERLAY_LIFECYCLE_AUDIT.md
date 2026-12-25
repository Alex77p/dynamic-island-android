# Overlay Lifecycle & Rendering Audit

Status: final source audit complete; focused regression tests expanded; latest code-head CI run #281 passed; screenshot baseline differences remain a non-blocking review item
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
- If touch-window removal fails while drawing-window removal succeeds, the lifecycle retains touch ownership. A subsequent full attach now removes that orphan first and refuses to stack a new drawing window if cleanup still fails.
- The invisible touch window remains independently touchable while the drawing window stays non-touchable during normal operation. If touch-window attachment fails and partial cleanup succeeds, the drawing window becomes the touchable fallback; a later successful touch-window retry restores the drawing window to non-touchable mode.
- A failed partial-add cleanup retains the corresponding window-ownership flag so detach can retry removal instead of treating a possibly attached window as absent.
- Retry preserves the drawing window's focusability (including active input/IME state).

## Regression coverage

- `OverlayWindowPolicyTest` covers touch-window retry eligibility, independent touch-window touchability, fallback flag composition and focusability preservation.
- `OverlayAttachmentLifecycle` is now the production state owner for drawing/touch window attachment. Injected WindowManager operations allow `OverlayAttachmentLifecycleTest` to exercise partial add failures, cleanup, touch-window retry, touch-before-drawing removal, idempotent detach, failed partial-add cleanup, failed-removal retry and orphaned-touch recovery.
- These JVM tests validate the production lifecycle state machine with simulated add/remove operations; they do not instantiate Android's real WindowManager or prove vendor-specific behavior. Android lifecycle behavior still requires device validation.

## Validation

- Latest code-head Android CI run #51799175964 (run #281): **workflow success**. Build, unit tests, lint, documentation validation and screenshot verification steps completed successfully.
- Screenshot verification emitted its configured non-blocking difference warning. No screenshot baselines were re-recorded; any visual baseline changes still require inspection of the actual/reference images.
- Screenshot baseline review remains open; it must be resolved from inspected actual/reference images rather than by suppressing the checks or blindly replacing references.
- Production signing and signed-APK steps were skipped in this pull-request run.
- CI does not replace device testing.
- Physical-device testing remains deferred to the next version.

## Guardrails

- Service startup/reconnection ownership belongs to PR #28.
- Do not redesign the overlay or change visual/gesture behavior without a demonstrated defect.
- Do not claim rendering/performance gains without measurements.
- Keep this PR separate and unmerged until explicitly authorized.
