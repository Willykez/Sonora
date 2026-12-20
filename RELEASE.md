# SONORA — Release & QA Guide

**App ID:** `com.sonora.player`  
**Architecture:** 100% offline-first, zero `INTERNET`, `RECORD_AUDIO`, or `MANAGE_EXTERNAL_STORAGE` permissions.

## Build Instructions

```bash
# Run local unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build release APK
./gradlew :app:assembleRelease
```

> **Note on Minification:** `isMinifyEnabled` is kept `false` in `app/build.gradle.kts` to avoid reflection stripping issues across Media3/AndroidX in automated container builds. Full ProGuard/R8 keep rules are provided in `app/proguard-rules.pro` if you enable minification for Play Store distribution.

## Real-Device Testing Checklist

- [ ] **Android 8.0–16.0 Permissions:** Verify `READ_EXTERNAL_STORAGE` (API 26–32) and `READ_MEDIA_AUDIO` / `READ_MEDIA_VIDEO` (API 33+) prompts, plus graceful empty state when denied.
- [ ] **Low-Memory Devices (e.g., Infinix / Samsung Galaxy A-series):** Scroll large 3-column album grids (500+ covers) and verify smooth Coil downsampling with zero OOMs.
- [ ] **Removable SD Card & SAF:** Mount a folder on an SD card, eject/reinsert the card, and confirm Storage Explorer handles missing/revoked URIs gracefully without crashing.
- [ ] **Headset & Bluetooth Controls:** Play/pause, skip next/previous, and verify audio pauses on `ACTION_AUDIO_BECOMING_NOISY` (unplugged headphones).
- [ ] **Lock-Screen & Background Playback:** Confirm `SonoraPlaybackService` foreground notification displays track metadata and artwork while the screen is off.
- [ ] **Portrait/Landscape Rotation & PiP:** Toggle portrait to landscape video player, lock orientation, trigger Picture-in-Picture, and verify seamless audio/video surface reattachment.
- [ ] **Process Recreation:** Kill the app from Recents after playing a track, reopen, and verify queue, shuffle/repeat state, and resume position restore from DataStore + Room.
- [ ] **Offline Audit:** Confirm zero network calls and confirm `AndroidManifest.xml` declares no `INTERNET`, `RECORD_AUDIO`, location, contacts, camera, or `MANAGE_EXTERNAL_STORAGE`.

## Permanent Release Signing (GitHub Secrets)

Add all four repository secrets in **GitHub → Settings → Secrets and variables → Actions** to switch CI automatically from debug-signed fallback to permanent release signing:

1. `ANDROID_KEYSTORE_BASE64` — Base64-encoded `.jks` keystore file
2. `ANDROID_KEYSTORE_PASSWORD` — Keystore store password
3. `ANDROID_KEY_ALIAS` — Signing key alias (e.g., `campus-connect-key`; CI automatically maps it to `upload` in the temporary CI keystore copy to match `app/build.gradle.kts`)
4. `ANDROID_KEY_PASSWORD` — Signing key password
