# Phase 3 — Hardware key remapping

## Status

Design and platform audit. No key events are intercepted by this change.

## Existing integration point

The app already hosts `IslandAccessibilityService`, which owns the Dynamic Island overlay and currently listens only for window-state changes. Its accessibility-service metadata has `flagDefault`, `canRetrieveWindowContent=false`, and no key-filtering capability. This is a suitable integration point for an explicitly opt-in key remapper, but the service must not request broader screen-content access.

## Platform constraints

- Android delivers hardware-key filtering to an AccessibilityService only when the service declares `android:canRequestFilterKeyEvents="true"` and requests `flagRequestFilterKeyEvents`.
- The user must explicitly enable the accessibility service in Android Settings. The app cannot silently grant this capability.
- Filtering is not universal: OEM firmware, key type, foreground app, and system-reserved shortcuts can affect delivery.
- The implementation must never promise interception of Power, Home, Recents, emergency/SOS, or other system-reserved keys.
- A key event should pass through unchanged unless the user has enabled a valid mapping for that exact key and gesture.
- Key-down/key-up pairs, repeat counts, long-press behavior, and cancellation must be handled without leaving a key logically stuck or swallowing unrelated events.

## Proposed first release

1. Add a dedicated **Hardware keys** settings page with a master switch, clear capability explanation, and a shortcut to Android Accessibility Settings.
2. Start with a small supported-key allow-list. Do not expose arbitrary keycodes.
3. Start with conservative actions that are already implemented by the host app (for example, toggle the Island or open the host app). Do not launch arbitrary shell commands or perform hidden actions.
4. Make volume-key remapping individually opt-in and off by default; explain that consuming volume keys can interfere with normal volume adjustment.
5. Keep mappings local in the existing private SharedPreferences store. No network access and no module permission expansion.
6. Add unit tests for mapping validation, key-down/key-up pairing, repeat handling, disabled pass-through, and unsupported-key pass-through.

## Implementation sequence

- [ ] Add the service capability and request key filtering only after the settings UX and explicit opt-in are in place.
- [ ] Add typed mapping storage with strict key/action allow-lists.
- [ ] Add the settings page and Android Settings deep link.
- [ ] Implement event dispatch with pass-through as the default.
- [ ] Add tests and accessibility/privacy documentation.
- [ ] Run unit tests, screenshot verification where applicable, debug/release builds, signing verification, and CI.
- [ ] Test on physical Android devices and record OEM limitations before calling the phase shipped.

## Acceptance criteria

- Default installation behavior is unchanged; no key is intercepted until the user enables the feature and configures a mapping.
- Disabling the feature immediately restores normal key behavior.
- Unsupported and system-reserved keys always pass through.
- The service continues to declare `canRetrieveWindowContent=false`.
- Settings explain that Android/OEM restrictions mean not every physical key can be remapped.
- Automated tests cover the event state machine and safe pass-through behavior.
