# Jarvis — Standalone Android Studio Build Guide

This project is ready to open and build directly in **Android Studio** using the included Gradle Wrapper, Firebase configuration, and debug signing keystore.

## Included Build & Configuration Files
- **Gradle Wrapper (Linux/macOS/Windows):**
  - `gradlew` (executable)
  - `gradlew.bat` (Windows)
  - `gradle/wrapper/gradle-wrapper.jar`
  - `gradle/wrapper/gradle-wrapper.properties` (`gradle-9.3.1-bin.zip`)
- **Firebase Configuration:**
  - `app/google-services.json` (package: `com.aistudio.jarvis.rxvtnq`, project: `gen-lang-client-0217455526`)
  - `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`, `recaptcha_site_key`)
  - `firebase.json`, `firestore.rules`, `firebase-blueprint.json`
  - **No `GEMINI_API_KEY` is required.** Gemini runs via Firebase AI Logic (`Firebase.ai`) and App Check.
- **Debug Signing Configuration:**
  - `debug.keystore` and `debug.keystore.base64` (alias: `androiddebugkey`, store/key password: `android`)
  - SHA-1: `05:10:02:D9:E6:4E:45:C5:1A:BE:26:86:7B:5A:4F:D7:A7:C9:6C:C5` (matches `app/google-services.json`)
  - SHA-256: `B3:31:CF:74:5C:4F:2A:CB:47:8A:67:18:BA:B2:3A:6C:DC:0E:9B:3A:EC:05:61:16:A4:19:8B:A8:52:4A:01:0A`

> **Note:** `debug.keystore` is listed in `.gitignore` so secrets aren't pushed to public Git repos. If you clone from Git and `debug.keystore` is missing, restore it from `debug.keystore.base64`:
> - **macOS / Linux:** `base64 -d debug.keystore.base64 > debug.keystore`
> - **Windows (PowerShell):** `[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content debug.keystore.base64 -Raw)))`

## Build a Debug APK
1. Open this folder in **Android Studio** (JDK 11+, Android SDK with API 37 installed — Android Studio creates `local.properties` automatically).
2. Wait for **Gradle Sync** to finish.
3. Build from Android Studio (**Build → Build Bundle(s) / APK(s) → Build APK(s)**) or terminal:
   - **macOS / Linux:** `./gradlew :app:assembleDebug`
   - **Windows:** `gradlew.bat :app:assembleDebug`
4. Output APK: `app/build/outputs/apk/debug/app-debug.apk`
5. Install on a connected device: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
   (Or copy `app-debug.apk` to your phone and open it to install.)
