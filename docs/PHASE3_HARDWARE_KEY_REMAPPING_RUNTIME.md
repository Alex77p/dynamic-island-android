# Phase 3 — Hardware key remapping runtime

## Implemented in this branch

- Dedicated Settings → Hardware keys page.
- Master switch defaults to off.
- User selects one supported key: Volume up or Volume down.
- User selects one conservative action: toggle the Island or open the host app.
- Accessibility Settings shortcut; Android requires the user to enable the service.
- Accessibility metadata declares key-filter capability while retaining `canRetrieveWindowContent=false`.
- Runtime requests `FLAG_REQUEST_FILTER_KEY_EVENTS` only while the feature is enabled and the selected key is supported.
- All unconfigured keys pass through. A consumed key-down is paired with its key-up; repeat events do not repeat the action.
- Mappings remain in the app's private SharedPreferences. No new permissions or network access.

## Limitations

- Only one volume key can be mapped in this first implementation.
- Volume remapping can interfere with ordinary volume adjustment.
- Android/OEM firmware may restrict key-event delivery. Power, Home, Recents, emergency/SOS, and arbitrary keys are not supported.
- The user must enable the accessibility service manually in Android Settings.
- Physical-device validation: confirmed working by the project owner on a Redmi A3x running Android 16 (non-rooted). This confirms the tested device/configuration; broader Android-version and OEM coverage remains future compatibility testing.

## Validation

- Physical-device test passed on Redmi A3x / Android 16 (non-rooted), reported by the project owner.
- CI Android build, unit tests, lint, and documentation checks passed for the implementation commit.

Unit tests cover the supported-key allow-list, disabled and unsupported pass-through, initial-down-only action dispatch, repeat handling, key-up pairing, and reset behavior.
