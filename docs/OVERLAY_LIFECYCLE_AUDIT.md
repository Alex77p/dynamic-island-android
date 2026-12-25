# Overlay Lifecycle & Rendering Audit

Status: lifecycle hardening and focused regression tests implemented; current-head build/test/lint CI passed; screenshot baseline review remains open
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
- Touch-window fallback flags/listener state are restored before retry, while current touchability and the drawing window's focusability (including active input/IME state) are preserved.

## Regression coverage

- `OverlayWindowPolicyTest` covers touch-window retry eligibility, fallback flag composition, touchability and focusability preservation.
- `OverlayAttachmentLifecycle` is now the production state owner for drawing/touch window attachment. Injected WindowManager operations allow `OverlayAttachmentLifecycleTest` to exercise partial add failures, cleanup, touch-window retry, touch-before-drawing removal, idempotent detach, failed-removal retry and orphaned-touch recovery.
- These JVM tests validate the production lifecycle state machine with simulated add/remove operations; they do not instantiate Android's real WindowManager or prove vendor-specific behavior. Android lifecycle behavior still requires device validation.

## Validation

- Current-head Android CI run #51795557379: **workflow success**. Documentation validation and the primary build/unit-test/lint step passed; the one-time retry was available for the transient Robolectric Maven artifact-fetch failure.
- The separate screenshot verification step is explicitly non-blocking. It reported three mismatches (`appScreensDark`, `appScreens`, `settingsWithSwitch`); the screenshots were not re-recorded because the generated comparison artifacts were not available for a reliable baseline update in this review. Existing Settings UI drift (including the Hardware keys row) is a known candidate, not proof that every mismatch has the same cause.
- Screenshot baseline review remains open; it must be resolved from inspected actual/reference images rather than by suppressing the checks or blindly replacing references.
- Production signing and signed-APK steps were skipped in this pull-request run.
- CI does not replace device testing.
- Physical-device testing remains deferred to the next version.

## Guardrails

- Service startup/reconnection ownership belongs to PR #28.
- Do not redesign the overlay or change visual/gesture behavior without a demonstrated defect.
- Do not claim rendering/performance gains without measurements.
- Keep this PR separate and unmerged until explicitly authorized.
