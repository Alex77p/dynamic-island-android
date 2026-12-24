# Phase 4 — Standalone Edge Bar module design

## Goal

Deliver an independently installable **Edge Bar** module that exposes a compact, user-configurable app/shortcut panel through Dynamic Island. The module is optional, has its own package and settings, and can be installed or removed without changing the core app's release cadence.

## Architecture decision

Use the existing first-party module SDK and keep all cross-app rendering inside the trusted Dynamic Island host.

- The Edge Bar module owns its configuration, app/shortcut catalogue, ordering, labels, and module lifecycle.
- The host owns any system-facing gesture surface and renders the panel. The module must not create its own overlay window.
- The module communicates declaratively through a versioned SDK contract (configuration + actions); it does not send arbitrary Views, remote layouts, or executable payloads.
- The existing module service remains the trust boundary. Only the host may draw over other apps; the module gets no AccessibilityService, notification-listener, or draw-over-other-apps permission.
- A normal module Activity may provide setup, preview, and management screens when opened visibly.

This is required by the current module security model: modules supply cards/tools/tiles and cannot draw UI in the island or use the prohibited overlay permission. A standalone module that independently draws a persistent edge overlay would violate that model.

## Implementation update — standalone module foundation

The first independent module scaffold is now present on the Phase 4 branch:

- `modules/edgebar` is a separate Android application with its own package, service, private preferences, and settings Activity.
- The Activity is declared only as the module's settings destination. It has no MAIN/LAUNCHER intent filter and is opened through the host's Modules tab.
- The module picker queries launcher activities only and caps the selected list at 12 entries; it does not request QUERY_ALL_PACKAGES.
- The settings screen persists the enabled state, selected packages, and default launch mode locally.
- The SDK payload now carries an explicit enabled bit. The host aggregates that state and owns the gesture handle and panel.
- The host renderer makes the panel touchable only while shown and re-resolves the selected package at tap time. Windowed, Wide and Split-screen tile use a guarded best-effort freeform request with explicit bounds; a rejected request falls back to Standard. Last Used repeats the last accepted launch-mode request; a rejected freeform request is recorded as Standard, while Android may still ignore an accepted windowing hint.

This is an implementation-in-progress, not a completed Phase 4 release. CI and on-device validation are still required. Per-app launch overrides and ordered favorites are implemented. Theme/icon customization, Android deep shortcuts, and broad OEM compatibility validation remain outside the current first-release implementation.

## User experience

1. Install Edge Bar from Modules → Get more and explicitly approve/enable it.
2. Open its settings to select up to 12 launchable apps, reorder favorites, choose a global launch mode and per-app overrides, and configure the host-owned gesture preferences.
3. Trigger the panel using the host-owned handle when enabled. Gesture compatibility testing is deferred; the host renderer and app-launch behavior are validated separately.
4. The host renders a translucent native panel with resolved app icons and labels; tapping an entry launches an explicitly selected installed app using its configured launch mode.
5. Disabling or removing the module immediately removes its edge-bar contribution and stops its background work.

## Scope for the first release

- Separate Android application under `modules/edgebar`, using the current module SDK.
- Settings Activity, module service, selected-app model, ordered favorites, persistence, and tests.
- Host/SDK contract for a bounded list of declarative edge-bar entries and validated action callbacks.
- Host-side gesture and rendering integration, gated behind an explicit opt-in and off by default.
- App picker limited to user-selected launch targets; no broad package enumeration.
- Global default app-launch mode plus per-app overrides, with persisted preferences.
- Launch modes: **Standard**, **Windowed**, **Wide**, **Split-screen tile**, and **Last Used**.
- Best-effort freeform launch requests with clear platform caveats and fallback to Standard when Android rejects the request.
- Accessible labels and touch targets, keyboard/switch navigation where supported, reduced-motion behavior, and predictable dismissal.
- No analytics, trackers, ads, or network permission.
- No arbitrary module-supplied layouts, code execution, or broad package visibility.

## App launch behavior

The launch-mode selector is a user preference, not a promise that Android or every target app supports every windowing mode.

| Mode | Intended behavior | Platform caveat |
|---|---|---|
| **Standard** | Launch through the app's normal launcher intent. This is the default and universal fallback. | Supported for ordinary launchable apps. |
| **Windowed** | Request a freeform/floating window when the OS, device configuration, and target app permit it. | The request uses guarded reflection and may be blocked by Android hidden-API policy. |
| **Wide** | Request a wider launch area/bounds while retaining a normal app task. | Treat bounds as a best-effort hint; Android may ignore or resize them, and orientation is not guaranteed. |
| **Split-screen tile** | Request a half-width freeform tile positioned at the left side of the display. | This is not Android's native split-screen organizer; Android/OEM policy may reject or ignore freeform. |
| **Last Used** | Reuse the last accepted launch-mode request recorded for that app; if none exists, use Standard. | A rejected freeform request is recorded as Standard; a successfully accepted request may still be adjusted or ignored by Android. |

Implementation rules:

- Store a global default and per-package overrides. A per-app override takes precedence.
- Keep **Standard** as the initial default and the unconditional fallback.
- Resolve the effective mode at tap time, then pass a constrained launch request from the host. The module cannot issue arbitrary intents or window-management commands.
- Use public launch-bounds APIs plus a guarded reflective request to Android's freeform windowing option. Hidden-API policy may block the reflective call; never request exemptions, privileged permissions, root, Shizuku, or ADB to bypass that policy.
- Treat freeform as best-effort: a successful `startActivity` call only confirms that Android accepted the launch request, not that every OEM will present the exact requested geometry.
- Do not silently change system developer settings, force orientation, resize unrelated tasks, or request root/Shizuku/ADB privileges.
- Settings must explain that freeform is best-effort and Standard is the fallback; the current screen includes this compatibility note.

## Platform constraints and fallback

Android reserves screen-edge gestures for system navigation on many devices. The implementation must not promise that a swipe gesture is available on every OEM/navigation mode. Test gesture conflicts on gesture and three-button navigation, and on at least one non-Pixel OEM. If a safe gesture cannot be detected without stealing Back navigation, keep the module usable through its host tool/tile and visible Activity; do not work around the conflict with a second overlay permission or an AccessibilityService inside the module.

Windowing behavior is similarly device- and app-dependent. Windowed, Wide and the half-width Split-screen tile are best-effort freeform requests; Android may ignore or reject them. Standard launch must remain available for every launchable target and is used when a freeform request is rejected.

## Security and privacy

- No `SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE`, notification-listener, SMS, all-packages, install-packages, or all-files permission in the module.
- Host validates the calling module UID and certificate as it does for existing module calls.
- Only explicit user-selected launch targets/actions are exposed; no silent app launching or background UI.
- Validate package/launcher targets against installed launchable apps at action time; reject arbitrary component names and malformed requests.
- Store configuration locally. No network access is needed.
- Respect module enabled/disabled state and clear host registrations on disconnect, disable, or uninstall.

## Acceptance criteria

- Module builds as an independent APK and passes catalog/schema/security review.
- Install, approve, enable, configure, disable, and remove flows work through the existing module manager.
- Host renders only validated declarative entries; malformed, oversized, stale, or unauthorized payloads are rejected.
- The edge gesture does not prevent Android Back navigation; where gesture support is unavailable, the fallback remains functional.
- Global and per-app launch preferences persist across process restart and have deterministic precedence.
- Standard launches through the normal launcher intent. Windowed, Wide and Split-screen tile are best-effort freeform requests with Standard fallback; Last Used repeats the last accepted launch-mode request; Android may still ignore a freeform hint.
- No hidden-API exemptions, privileged settings, root, Shizuku, or ADB are required for launch modes.
- Panel rows expose app labels to accessibility services, use touch targets above 48 dp, support system text scaling and reduced motion. Dynamic theme/icon customization remains open.
- Current Robolectric tests cover SDK payload validation and preference defaults, ordered favorites, migration and per-app mode precedence. Action authorization, launch-mode fallback and lifecycle-specific tests remain open.
- Physical validation includes Redmi A3x / Android 16 plus another Android device/navigation mode before a general compatibility claim.

## Implementation sequence

### Milestone 4.2 — Host renderer

**Implemented, CI-validated, and physically displayed on Redmi A3x / Android 16.**

- Keeps the AccessibilityService context for `WindowManager` so the host uses its accessibility-overlay window token; application context is limited to package/resource work.
- Bounds panel width to the available display width and constrains the app list to a scrollable viewport for up to 12 entries.
- Cancels competing property/spring animations when reversing visibility, and guards reduced-motion settings reads.
- Debug preview confirms attachment, layout, icon/label rendering, and animation on the user's device. This does not validate app launching or gestures.

### Milestone 4.3 — Gesture engine

**Native input refinement implemented and automated tests added; physical validation remains deferred to Maturing.**

- Adds a host-owned, default-off edge handle using the AccessibilityService overlay context.
- Uses Android `VelocityTracker` for fling velocity and `ViewConfiguration` touch-slop/minimum-fling thresholds; fast, deliberate flicks can be recognized without weakening the configured distance threshold for slower swipes.
- Cancels ambiguous multi-pointer gestures and recycles velocity tracking on up, cancel, and detach to avoid stale gesture state.
- The transparent 48 dp touch target is inset 32 dp from the physical right edge; only a narrow pill is visible, leaving the usual system-back start zone unobstructed.
- Tap toggles the panel; an inward horizontal swipe opens it; an outward swipe dismisses it.
- The handle is non-focusable and does not consume Android Back. The existing host renderer remains non-touchable; the handle is the only touch target in this milestone.
- Gesture options are exposed in the module settings. Native press feedback uses short ViewPropertyAnimator scale transitions; physical gesture validation remains deferred, and no OEM compatibility claim is made.
- The handle is attached only while the gesture preference is enabled and at least one validated Edge Bar entry is available.
- System navigation behavior varies by OEM and navigation mode; test both gesture and three-button navigation before making compatibility claims.

### Milestone 4.1 — SDK architecture and contract

**Status: implemented and CI-validated on the Phase 4 branch; final review and device integration checks remain.**

- Added module SDK artifact version 2.4.0 and host contract API 3.
- Added a versioned declarative payload containing only explicit app package targets, labels, stable IDs and constrained launch-mode identifiers.
- Bounded payloads to 12 entries; validates package-name syntax, unique IDs/packages, label/ID lengths and the five supported launch-mode identifiers.
- Appended AIDL methods without reordering existing transactions; existing card/tool/tile calls retain their positions.
- Host authenticates the calling module UID, validates and normalizes payloads, and clears Edge Bar state on module disconnect/disable.
- Added Robolectric contract tests for valid payloads, unsupported versions/modes, malformed/duplicate targets and entry limits.
- This milestone does **not** render a panel or activate edge gestures. Host rendering and interaction are Milestone 4.2/4.3.

### Milestone 4.4 — App launcher and launch modes

**Implemented in the Phase 4 branch; physical launch-mode validation remains.**

- Select up to 12 launchable apps without `QUERY_ALL_PACKAGES`.
- Resolve icons and labels in the host at render time and re-check launchability before opening.
- Support Standard, Windowed, Wide, half-width Split-screen tile and Last Used, with Standard fallback.
- Allow a global default and per-app launch-mode overrides.

### Milestone 4.5 — Favorites and configuration

**Implemented in the Phase 4 branch; device persistence verification remains.**

- Persist the selected favorites and their display order; migrate the earlier set-based preference format deterministically.
- Provide controls to move favorites to the top, up, down or bottom.
- Persist enabled state, global mode and per-app overrides locally.

### Milestone 4.7 — Reliability and validation

**Automated preference and SDK contract tests are included; full integration validation remains.**

- Test preference defaults, ordered favorites, legacy migration and per-app mode precedence.
- Verify module reconnect/service restart, repeated open/close, stale app handling, accessibility, performance and lifecycle cleanup on-device.
- Gesture refinement and navigation-conflict testing are explicitly deferred.

### Milestone 4.8 — Packaging and release

**Source/package audit and CI are the Phase 4 exit gates; physical validation and production release packaging are deferred to Maturing.**

- Confirm independent host/module application IDs, module metadata, catalogue entries, privacy/permission declarations and branding links.
- Keep the PR draft and unmerged through Phase 4 review.
- Produce and verify signed production APKs in the Maturing/release workstream after device validation and explicit release authorization.

## Explicit non-goals

- Replacing Android's system Back/Home/Recents gestures.
- A module-owned persistent overlay or accessibility service.
- Broad app-drawer replacement or unrestricted package enumeration.
- Hidden-API exemptions, privileged device settings, or forced unsupported window modes.
- Requiring root, Shizuku, ADB, or privileged system APIs.


## Smart Edge source reuse — appearance layer

The Edge Bar module now includes an adapted version of Smart Edge's live handle preview
(EdgeHandlePreviewView.kt) and its corresponding appearance settings. The upstream
preview is retained under the MIT terms and attributed in
modules/edgebar/THIRD_PARTY_NOTICES.md.

The module stores only the preview/appearance fields it uses. It publishes validated
appearance values through the existing module payload; the host-owned gesture surface
renders the configured pill, color, opacity, thickness, height, side and vertical position.
The upstream `EdgeHandleView.kt` was audited as a behavioral reference. Its independent
automation/root/Shizuku pass-through, brightness/volume seek, drag-to-reposition, and
internal-insets machinery were not transplanted because those paths depend on Smart Edge's
own services and permissions. The host implementation instead uses native
`VelocityTracker` and `ViewConfiguration` thresholds for fast-flick recognition, explicit
multi-pointer cancellation, and deterministic tracker cleanup while preserving our existing
SDK action contract and host-owned overlay boundary.

Independent Smart Edge overlay/accessibility/notification services and root/Shizuku
automation are not copied into the module. The host continues to own its single overlay
and accessibility service. No additional runtime permission is introduced.

Physical behavior remains reserved for the final Maturing workstream.


## Final source-audit hardening — 2026-12-24

- The host accepts Edge Bar payloads only from the dedicated first-party Edge Bar package; other approved modules cannot register edge-panel entries.
- The host re-validates the calling UID and payload, rejects malformed parcel data inside the Binder boundary, and ignores callbacks from stale/disconnected module bindings.
- The open panel is non-modal: taps outside the panel pass through to the underlying app and dismiss the panel. The overlay becomes non-touchable again after dismissal.
- Handle-width settings now use one 40–72 dp control and the same bounds in the SDK contract and host gesture controller.
- Gesture trackers are recycled when a handle is detached or removed during side reconfiguration.

### Automated Phase 4 exit gate

Phase 4 is ready to leave implementation only after the latest branch head passes Android CI (build, all unit tests, lint, documentation/catalogue validation) and the source audit confirms: no Edge Bar-owned overlay/accessibility/notification permissions; host-only overlay ownership; dedicated-module UID gating; bounded payload validation; deterministic settings persistence; gesture cancellation/cleanup; panel dismissal and reduced-motion handling; app-launch revalidation and Standard fallback; and third-party license notices.

Physical-device checks and production signing/install verification remain in Maturing. This phase does not claim OEM freeform compatibility or physical gesture validation.


### Dismissal and accessibility details

The host panel provides a labelled, keyboard/switch-accessible close control. Taps outside the panel are delivered to the foreground app and dismiss the panel; the panel window is limited to its visible height so it does not reserve a full-screen touch region. The handle and app rows expose spoken labels, and the app rows retain a 62 dp minimum height.
