# Releasing

Every push to `main` runs Android CI and republishes the website. A **tag** publishes a GitHub release.

## One-time setup

### 1. Website from GitHub Actions

GitHub → **Settings → Pages → Build and deployment → Source: GitHub Actions**.

### 2. One shared release keystore

The host app, every first-party module, the live signed module catalogue, and tagged releases must use the same keystore. The workflows all read the same four repository secrets; the signing key is never committed to the repository.

On your computer, encode your release `.jks` as one line of Base64:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("dynamic-island-release.jks")) | Set-Clipboard
```

On macOS/Linux (including Termux), use `base64 -w0 dynamic-island-release.jks`. On macOS, use `base64 < dynamic-island-release.jks | tr -d '\\n'`.

The secret must contain only the Base64 text produced from the **binary .jks file**. Do not include the command itself, a filename, a PEM certificate, or raw binary data. The CI decoder tolerates wrapped lines, URL-safe Base64, and missing trailing padding, then validates the keystore and alias before building.

GitHub → your repository → **Settings → Secrets and variables → Actions → New repository secret**. Configure these exact names:

| Secret | Value |
|---|---|
| `SIGNING_KEY` | Base64 text of the complete `.jks` file |
| `ALIAS` | Key alias inside the keystore |
| `KEY_STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Private-key password |

All four secrets are required by Android CI and the tagged Release workflow. The Website workflow also uses them to sign the live module catalogue; when they're absent, it publishes the site without updating that signed catalogue.

Keep an offline backup of the `.jks` and its passwords. Losing the key means existing signed installs cannot be updated in place.

## Each release

1. Bump `versionName`/`versionCode` in `app/build.gradle.kts` and any changed module's `build.gradle.kts`; keep `docs/features.json` in sync.
2. Add the release notes to `CHANGELOG.md` and update `ROADMAP.md`.
3. Run `python3 tools/gen_docs.py`, commit, and push to `main`. CI must pass.
4. Create and push a version tag, for example: `git tag v2.4.3 && git push origin v2.4.3`.
5. The Release workflow builds all APKs, verifies that every APK uses the certificate from the configured keystore, and publishes the APKs plus `update.json`. The Updater reads `releases/latest/download/update.json`; a manually created release without that file is invisible to the in-app Updater.

Bump a module's `versionCode` whenever it changes, or the Updater won't offer it. Never use a different signing key for the host and its first-party modules.