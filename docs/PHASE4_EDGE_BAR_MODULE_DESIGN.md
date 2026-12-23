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

## User experience

1. Install Edge Bar from Modules → Get more and explicitly approve/enable it.
2. Open its settings to choose enabled edge, activation sensitivity, panel width, theme behavior, and selected shortcuts.
3. Trigger the panel using a host-mediated edge gesture only if the host can recognize it without breaking Android system navigation. Provide a visible in-app preview and a tool/tile fallback regardless.
4. The host renders a native panel using the user's theme; tapping an entry invokes a validated module action or launches an explicitly selected installed app.
5. Disabling or removing the module immediately removes its edge-bar contribution and stops its background work.

## Scope for the first release

- Separate Android application under `modules/edgebar`, using the current module SDK.
- Settings/preview Activity, module service, app/shortcut model, persistence, and tests.
- Host/SDK contract for a bounded list of declarative edge-bar entries and validated action callbacks.
- Host-side gesture and rendering integration, gated behind an explicit opt-in and off by default.
- Accessible labels and touch targets, keyboard/switch navigation where supported, reduced-motion behavior, and predictable dismissal.
- No analytics, trackers, ads, or network permission.
- No arbitrary module-supplied layouts, code execution, or broad package visibility.

## Platform constraints and fallback

Android reserves screen-edge gestures for system navigation on many devices. The implementation must not promise that a swipe gesture is available on every OEM/navigation mode. Test gesture conflicts on gesture and three-button navigation, and on at least one non-Pixel OEM. If a safe gesture cannot be detected without stealing Back navigation, keep the module usable through its host tool/tile and visible Activity; do not work around the conflict with a second overlay permission or an AccessibilityService inside the module.

## Security and privacy

- No `SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE`, notification-listener, SMS, all-packages, install-packages, or all-files permission in the module.
- Host validates the calling module UID and certificate as it does for existing module calls.
- Only explicit user-selected launch targets/actions are exposed; no silent app launching or background UI.
- Store configuration locally. No network access is needed.
- Respect module enabled/disabled state and clear host registrations on disconnect, disable, or uninstall.

## Acceptance criteria

- Module builds as an independent APK and passes catalog/schema/security review.
- Install, approve, enable, configure, disable, and remove flows work through the existing module manager.
- Host renders only validated declarative entries; malformed, oversized, stale, or unauthorized payloads are rejected.
- The edge gesture does not prevent Android Back navigation; where gesture support is unavailable, the fallback remains functional.
- Panel supports dynamic theme, large text, TalkBack, minimum 48 dp targets, and reduced motion.
- Unit tests cover payload validation, action authorization, configuration persistence, and module lifecycle.
- Physical validation includes Redmi A3x / Android 16 plus another Android device/navigation mode before a general compatibility claim.

## Implementation sequence

1. Extend the SDK with a narrowly scoped, versioned edge-bar contract and host-side validation.
2. Add host rendering/gesture support behind a default-off feature flag.
3. Build the standalone `modules/edgebar` app and catalogue entry.
4. Add tests, documentation, CI/security checks, and signed APK packaging.
5. Validate on physical devices before enabling catalogue distribution.

## Explicit non-goals

- Replacing Android's system Back/Home/Recents gestures.
- A module-owned persistent overlay or accessibility service.
- Broad app-drawer replacement or unrestricted package enumeration.
- Requiring root, Shizuku, ADB, or privileged system APIs.
