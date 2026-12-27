# Kinetiq — Android Video Streaming App

**Kinetiq** is a Jetpack Compose / Material 3 Android video streaming app (`com.aistudio.kinetiq.vxrmkq`) with Media3 ExoPlayer playback, official YouTube Data API v3 integration, vertical Shorts, Google Sign-In via Firebase Auth, Firestore cloud sync, offline downloads for authorized platform videos, Creator Studio, and Google Play Billing integration.

## Build an APK with GitHub Actions

A GitHub Actions workflow is included at `.github/workflows/android-apk.yml`.

1. **Push this repository to GitHub** (`main` or `master`).
2. Open the **Actions** tab on GitHub — the **Build Android APK** workflow runs automatically on every push.
3. Once it finishes, open the run and download the **`kinetiq-debug-apk`** artifact (`app-debug.apk`).

You can also trigger a build manually via **Actions → Build Android APK → Run workflow** and choose `debug` or `release`.

## GitHub Secrets Configuration

Go to **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Required? | Purpose |
| --- | --- | --- |
| `GOOGLE_SERVICES_JSON_BASE64` | Required for Firebase Auth / Firestore if `app/google-services.json` is omitted from GitHub | Base64-encoded `app/google-services.json` so Google Sign-In and Firestore work in CI-built APKs. |
| `YOUTUBE_API_KEY` | Optional to build; required for live YouTube content | Injected into `.env` and `BuildConfig.YOUTUBE_API_KEY` via the Secrets Gradle Plugin. |
| `DEBUG_KEYSTORE_BASE64` | Optional | Overrides `debug.keystore.base64` if you rotate or remove the checked-in debug keystore. |
| `RELEASE_KEYSTORE_BASE64` | Required for `release` builds | Base64-encoded upload keystore (`.jks`, alias `upload`). |
| `STORE_PASSWORD` | Required for `release` builds | Password for the release keystore. |
| `KEY_PASSWORD` | Required for `release` builds | Key password for alias `upload`. |

> **Security Note:** Never commit `.env`, `my-upload-key.jks`, or real API keys to GitHub. Android APKs can be decompiled, so avoid sharing APKs publicly if they embed a live `YOUTUBE_API_KEY` — move YouTube API requests behind a backend proxy before production launch.

## Firebase & Google Sign-In

- `app/google-services.json` is pre-configured for the provisioned Firebase project and matches the SHA-1 of `debug.keystore.base64` so Google Sign-In works in debug APKs built by GitHub Actions.
- For **release** APKs, add your release keystore's **SHA-1** and **SHA-256** fingerprints in the Firebase Console under Project Settings → Your apps.

## Local Build

```bash
# Ensure debug.keystore exists (matches app/google-services.json SHA-1)
base64 -d debug.keystore.base64 > debug.keystore

# Copy .env.example to .env and set YOUTUBE_API_KEY if desired
cp .env.example .env

# Build debug APK
./gradlew :app:assembleDebug
```

The generated APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
