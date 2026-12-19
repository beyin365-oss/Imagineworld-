# ImagineWorld

**ImagineWorld** is a standalone native Android multiplayer 3D treasure-hunting adventure built with **Kotlin**, **Jetpack Compose**, **OpenGL ES 2.0**, and **Firebase** (Authentication, Cloud Firestore, App Check, and Firebase AI Logic). Players explore 3D biomes, discover hidden relics, describe inventions in natural language, and preview/deploy AI-generated 3D contraptions live inside the running world.

---

## Key Features
- **Live 3D Engine (OpenGL ES 2.0)**: Smooth terrain meshes, sky dome with atmospheric lighting/clouds, animated Fresnel water, shadows, particle effects, articulated explorer characters, and 3 distinct biomes (*Sunspire Ruins*, *Amber Canyon*, *Aurora Peaks*).
- **Continuous In-World AI Invention System**: Open the AI Invention Workshop overlay without pausing or leaving the 3D world (with Auto-Run cruise momentum), generate inventions via Firebase AI Logic, and preview/position/rotate holograms directly on the terrain before deploying.
- **Real Multiplayer & Persistence**: Google Sign-In via Jetpack Credential Manager, live multiplayer lobbies/rooms, global leaderboard, achievements, match history, and saved blueprint library backed by Cloud Firestore.
- **Standalone Android Experience**: Edge-to-edge UI, immersive fullscreen gameplay with `FLAG_KEEP_SCREEN_ON`, rotation/foldable `configChanges` support, `adjustResize` keyboard handling, live `ConnectivityManager` offline/reconnection banner, and custom adaptive launcher icon.
- **Google Play In-App Updates**: Official Play Core In-App Updates integration (`Flexible` & `Immediate` flows) with graceful failure/cancellation handling and honest sideloaded-APK status reporting.

---

## App Identity & Current Version
- **App Name**: `ImagineWorld`
- **Application ID**: `com.aistudio.imagineworld.kq7xmv`
- **Current Version**: `versionName = "1.0"`, `versionCode = 1`
- **SDK Levels**: `minSdk = 24`, `targetSdk = 37`, `compileSdk = 37`
- **Primary Branch**: `main`

---

## Project Architecture

```text
app/src/main/java/com/example/
├── MainActivity.kt              # Entry point, App Check init, edge-to-edge, connectivity & update banners
├── auth/                        # Google Sign-In (Credential Manager) & sign-out helpers
├── data/
│   └── GameRepository.kt        # Cloud Firestore repository, caching, room sync, leaderboard & blueprints
├── engine/
│   ├── GameSimulation.kt        # Physics, movement, auto-run cruise, obstacles, placement preview & particles
│   ├── GlMeshBuilder.kt         # Procedural 3D geometry (terrain, water, trees, ruins, inventions)
│   ├── ImagineWorldRenderer.kt  # OpenGL ES 2.0 multi-mode shaders & rendering pipeline
│   ├── WorldDefinition.kt       # Biome definitions, terrain heightfields, props, clues & treasure spots
│   └── WorldGlView.kt           # GLSurfaceView touch/orbit/placement input handler
├── firebase/
│   ├── AppCheckInit.kt          # Debug App Check (debug) / reCAPTCHA Enterprise (release)
│   └── FirestoreErrorHandler.kt # Structured error handling & diagnostics
├── model/                       # Firestore @IgnoreExtraProperties models, UiState, biomes, achievements
├── network/
│   └── ConnectivityMonitor.kt   # ConnectivityManager.NetworkCallback Flow
├── update/
│   ├── AppUpdateState.kt        # Sealed UI state for Google Play updates
│   ├── AppVersionInfo.kt        # BuildConfig version metadata, Play install detection & update policy
│   └── PlayUpdateManager.kt     # Flexible & Immediate Play Core update lifecycle manager
└── ui/
    ├── AppViewModel.kt          # MVVM StateFlow state holder
    ├── components/              # Shared Compose widgets (including AppUpdateBanner & AppVersionUpdateCard)
    ├── screens/                 # Auth, Hub, Lobby, WaitingRoom, WorldSelect, Character, Workshop, Gameplay, Profile, Leaderboard
    └── theme/                   # Material 3 colors, typography (Outfit / Plus Jakarta Sans / JetBrains Mono), shapes
```

Other important files:
- `app/build.gradle.kts` — App module configuration, dependencies, signing configs, and version numbers.
- `gradle/libs.versions.toml` — Centralized dependency Version Catalog.
- `app/proguard-rules.pro` — R8/ProGuard keep rules for Firebase, Firestore models, Credential Manager, Play Updates, Moshi, Retrofit, and OkHttp.
- `app/google-services.json.template` — Sanitized Firebase config template (the real `app/google-services.json` is git-ignored).
- `docs/templates/firebase_applet_config.xml.template` — Sanitized Firestore/reCAPTCHA config template.
- `firestore.rules` / `firebase.json` / `firebase-blueprint.json` / `firestore.test.js` — Firestore security rules and tests.
- `docs/UPDATES_AND_RELEASE.md` — Full versioning, Play In-App Updates, sideloading, and release checklist.

---

## Core Dependencies
- **UI**: Jetpack Compose BOM (`2026.06.01`), Material 3, Material Icons Extended, Activity Compose, Lifecycle Compose
- **Backend & AI**: Firebase BOM (`35.1.0`) — Auth, Cloud Firestore, Firebase AI Logic, App Check (`recaptcha` & `debug`)
- **Identity**: Jetpack Credential Manager (`1.5.0`) + Google ID (`1.1.1`)
- **Updates**: Google Play In-App Updates (`com.google.android.play:app-update-ktx:2.1.0`)
- **Networking / Data**: Retrofit (`2.12.0`), OkHttp (`4.10.0`), Moshi (`1.15.2`), Room (`2.7.0`), Kotlin Coroutines (`1.10.2`)
- **Testing**: JUnit (`4.13.2`), Robolectric (`4.16.1`), Coroutines Test (`1.10.2`)

---

## Building Independently Outside Google AI Studio

### Prerequisites
- **JDK 17+** (Android Gradle Plugin `9.1.1`)
- **Android Studio** (or command-line Android SDK with API 37 platform installed)
- A **Firebase project** with:
  - Google Sign-In enabled in Firebase Authentication
  - Cloud Firestore created and `firestore.rules` deployed
  - Firebase AI Logic enabled
  - App Check configured (Debug provider for development; reCAPTCHA Enterprise for release)

### Setup Steps
1. **Clone the repository**:
   ```bash
   git clone <YOUR_GITHUB_REPO_URL>
   cd <REPO_DIR>
   git checkout main
   ```
2. **Configure Firebase**:
   - Copy `app/google-services.json.template` to `app/google-services.json` and download the real file from your Firebase Console for package name `com.aistudio.imagineworld.kq7xmv`.
   - Register your **debug** and **release** keystore SHA-1 / SHA-256 fingerprints in Firebase Console (required for Google Sign-In).
   - Copy `docs/templates/firebase_applet_config.xml.template` to `app/src/main/res/values/firebase_applet_config.xml` and set your `firestore_database_id` and `recaptcha_site_key`.
3. **Keystore Setup**:
   - For debug builds, ensure a `debug.keystore` exists at the project root (or adjust `debugConfig` locally if using `~/.android/debug.keystore`).
   - For release builds, create/supply your upload keystore (alias `upload`) and export:
     ```bash
     export KEYSTORE_PATH=/path/to/my-upload-key.jks
     export STORE_PASSWORD="your-store-password"
     export KEY_PASSWORD="your-key-password"
     ```
4. **Run tests & build**:
   ```bash
   # Unit tests
   ./gradlew :app:testDebugUnitTest

   # Debug APK & AAB
   ./gradlew :app:assembleDebug :app:bundleDebug

   # Signed Release APK & AAB (requires keystore env vars above)
   ./gradlew :app:assembleRelease :app:bundleRelease
   ```
5. **Install on a connected device**:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

---

## Updates & Distribution Summary
- **Google Play installs**: Automatically check Google Play via `PlayUpdateManager` using Flexible (background) or Immediate (high-priority / stale) update flows without losing user data.
- **Sideloaded APK installs**: Automatic Google Play updates are **not** available. Install a newer APK signed with the same key and a higher `versionCode` to upgrade in place safely.
- See [`docs/UPDATES_AND_RELEASE.md`](docs/UPDATES_AND_RELEASE.md) for the complete release checklist.

---

## Security & Git Hygiene
`.gitignore` excludes all sensitive and generated files:
- Keystores and signing credentials (`*.jks`, `*.keystore`, `*.keystore.base64`, `*.p12`, `*.key`, `keystore.properties`, `signing.properties`)
- Environment files (`.env`, `.env.*`, `local.properties`)
- Firebase service-account private keys (`*service-account*.json`, `*firebase-adminsdk*.json`)
- Machine-local Firebase config (`app/google-services.json`) — tracked via `.template` files instead
- Build outputs (`build/`, `app/build/`, `.build-outputs/`, `*.apk`, `*.aab`)

Never commit passwords, API secrets, or private keys to Git.
