# ImagineWorld — Updates, Versioning & Release Guide

This guide explains how **ImagineWorld** (`com.aistudio.imagineworld.kq7xmv`) handles versioning, future updates, data preservation, Google Play In-App Updates, and sideloaded APK upgrades.

---

## 1. Versioning System (`versionCode` & `versionName`)

App versions are defined in `app/build.gradle.kts` under `android.defaultConfig` and exposed at runtime via `com.example.update.AppVersionInfo` (reading `BuildConfig.VERSION_CODE` and `BuildConfig.VERSION_NAME`):

| Field | Current Value | Purpose |
|---|---|---|
| `applicationId` | `com.aistudio.imagineworld.kq7xmv` | Permanent app identity. **Never change this** or Android treats new builds as a separate app. |
| `versionCode` | `1` | Strictly increasing integer (`1`, `2`, `3`, ...). Android refuses to install an upgrade whose `versionCode` is not higher than the installed build. |
| `versionName` | `"1.0"` | Human-readable semantic version (`MAJOR.MINOR.PATCH`, e.g., `"1.1.0"`, `"1.1.1"`, `"2.0.0"`). |

### Rules for every future release
1. **Increment `versionCode` by at least `+1`** on every upload or APK release.
2. **Update `versionName`** following semantic versioning (`MAJOR.MINOR.PATCH`).
3. **Sign with the exact same release keystore** (`my-upload-key.jks`, alias `upload`) — Android blocks in-place upgrades if the signing certificate changes.
4. **Never wipe user data**:
   - Player accounts, XP, achievements, match history, leaderboard entries, and saved AI inventions are stored in **Cloud Firestore** keyed by the user's Google Sign-In `uid`.
   - Android preserves local app storage during in-place upgrades as long as `applicationId` and the signing key remain identical and `versionCode` increases.
   - Schema additions to Firestore models must keep `@IgnoreExtraProperties` and sensible Kotlin default values so older documents deserialize cleanly after updates.

---

## 2. Google Play In-App Updates (Play Store Builds Only)

ImagineWorld integrates the official **Google Play In-App Updates API** (`com.google.android.play:app-update-ktx:2.1.0`) in `com.example.update.PlayUpdateManager`:

- **Installer detection**: `AppVersionInfo.isPlayStoreInstall(context)` checks whether the app was installed from `com.android.vending` (Google Play).
- **Flexible updates (default, priority `0–3`)**:
  - Downloads in the background while the player keeps browsing/playing.
  - Shows a non-blocking notification banner when available, progress while downloading, and a **Restart to Update** banner once downloaded (`InstallStatus.DOWNLOADED`).
  - Calling `completeUpdate()` installs cleanly without clearing user data.
- **Immediate updates (critical, priority `4–5` or stale `>= 14` days)**:
  - Uses Google Play's full-screen update flow (`AppUpdateType.IMMEDIATE`) when critical multiplayer/API compatibility fixes are shipped.
  - Automatically resumes if interrupted (`UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS`) on `ON_RESUME`.
- **Graceful failure & cancellation handling**:
  - If the user taps **Later** or cancels (`Activity.RESULT_CANCELED`), the banner dismisses and the player can resume anytime from **Profile → APP VERSION & UPDATES**.
  - If the download fails or the device goes offline (`InstallStatus.FAILED` / `RESULT_IN_APP_UPDATE_FAILED`), the app displays a friendly message confirming that player data is safe and lets them retry later.

### Setting update priority on Google Play
When uploading a new AAB using the Google Play Developer Publishing API (or Play Console tools), set `inAppUpdatePriority`:
- `0–3`: Flexible background update.
- `4–5`: Immediate required update.

---

## 3. Sideloaded APK Installations (Important Limitation)

**Automatic Google Play in-app updates do NOT work for sideloaded APK installations.**

When ImagineWorld is installed directly from an `.apk` file (not from Google Play):
- `AppVersionInfo.isPlayStoreInstall(context)` returns `false`.
- The app honestly displays **Direct APK** in **Profile → APP VERSION & UPDATES** and explains that automatic Play updates are unavailable.
- **How to update sideloaded installs safely**:
  1. Bump `versionCode` (e.g., `1` → `2`) and `versionName` (e.g., `"1.0"` → `"1.1.0"`) in `app/build.gradle.kts`.
  2. Build the new APK signed with the **same signing key** used for the installed APK (`debug.keystore` for debug builds, or your release keystore for release builds).
  3. Distribute the new APK (e.g., via GitHub Releases, internal download link, or `adb install -r ImagineWorld-v1.1.0.apk`).
  4. On Android, installing the new APK **without uninstalling the old one** performs an in-place upgrade that preserves all local data, authentication state, and cloud progress.

> **Never ship production updates with `debug.keystore`.** Always keep your release upload keystore backed up securely outside Git.

---

## 4. Building Subsequent Releases

### Debug APK & AAB (testing / internal sideload)
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:bundleDebug
```
Outputs:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/bundle/debug/app-debug.aab`

### Signed Release APK & AAB (Google Play distribution)
Set signing environment variables (never commit these):
```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
```
Build both artifacts:
```bash
./gradlew :app:assembleRelease :app:bundleRelease
```
Outputs:
- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/bundle/release/app-release.aab` (upload this file to Google Play Console)

### Release Checklist
- [ ] Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`
- [ ] Confirm `applicationId` is still `com.aistudio.imagineworld.kq7xmv`
- [ ] Verify release keystore SHA-1 & SHA-256 are registered in Firebase Console (for Google Sign-In)
- [ ] Verify `firestore.rules` is deployed if schema/rules changed
- [ ] Run `./gradlew :app:testDebugUnitTest`
- [ ] Build signed `:app:bundleRelease` (and `:app:assembleRelease` if distributing directly)
- [ ] Test upgrading **over the previous version** (do not uninstall first) and verify login, saved inventions, achievements, and XP remain intact
- [ ] Tag the release in Git (`git tag v1.1.0 && git push origin main --tags`)
