# ST Music

Local-first Android music player built with Kotlin, Jetpack Compose and AndroidX Media3.

## Build configuration
- Version 1.1.0 (versionCode 2)
- Minimum Android 6.0 (API 23)
- Target Android API 36
- Media3 / ExoPlayer 1.11.1
- Local audio library; no account, ads, analytics or remote streaming.

## Features
- Device audio library via MediaStore
- Search by title, artist and album
- Queue playback from the filtered library
- Background playback via MediaSessionService
- Android media notification and lock-screen integration
- Previous, play/pause and next controls
- Seek bar and playback position
- Audio focus handling and headset-unplug pause

## Build
Requires JDK 17 and Gradle 8.13:
```bash
gradle assembleDebug
gradle assembleRelease
gradle bundleRelease
```
CI builds a debug APK, unsigned release APK and Android App Bundle.

## Publishing
CI release artifacts are unsigned. Configure a private upload keystore and GitHub Actions secrets before signing and uploading to Google Play. Never commit keystore files or passwords. Device testing, Play Console listing, screenshots, privacy policy and Data safety declaration are still required.
