# Ember

A privacy-first intermittent fasting tracker for Android, built with Kotlin and Jetpack Compose.
Fasting is the star: a big timer ring, detailed and honest "stage cards" about what your body is
doing, plus streaks, levels and badges. Weight, glucose and blood pressure are optional, quiet logs.

All data stays on the device in an encrypted database. There are no accounts, servers, analytics or ads.

The full product and build plan is in [docs/PLAN.md](docs/PLAN.md).

> Educational only, not medical advice.

## Status

All phases (0–10) of docs/PLAN.md are implemented:

- Design system, fasting engine + Home timer (including "started earlier" backdating),
  sourced stage cards, schedules and alerts, history/streaks/levels/badges/goals, widget.
- Health logs with Health Connect sync and trend charts with fasting bands.
- Chatty onboarding with safety check and permissions, spotlight tour (replayable).
- Settings: units, height, logs, Health Connect, encrypted Google Drive backup/restore,
  CSV export, app lock (hides the app in Recents), delete-all, privacy policy, sources.
- Weekly recap (Sunday ~6 pm) with a shareable card; splash screen.

### Google Drive backup setup (one-time)

Drive backup needs an OAuth client in Google Cloud. No secret is stored in the app.

1. In Google Cloud Console, create a project, enable the **Google Drive API**, and set up the
   OAuth consent screen. "Testing" mode is fine; add your Google account as a test user.
2. Create an **OAuth client ID** of type **Android** with package `ca.yashjani.ember` and your
   signing key's SHA-1. For debug builds, get it with `.\gradlew.bat signingReport`.
3. Reinstall. Settings → Back up now then asks you to pick an account.

## Requirements (Windows)

- **JDK 17 or newer**, with `JAVA_HOME` pointing at it, for example `C:\Program Files\Java\jdk-17`.
  The `java` on your `PATH` doesn't matter; Gradle uses `JAVA_HOME`.
- **Android SDK** with platform `android-37.2` and platform-tools. Set `ANDROID_HOME`
  (usually `%LOCALAPPDATA%\Android\Sdk`), or create `local.properties` with
  `sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk`.
  Install the platform with:

  ```powershell
  & "$env:ANDROID_HOME\cmdline-tools\latest\bin\sdkmanager.bat" "platforms;android-37.2" "platform-tools"
  ```

- An Android 9+ (API 28) phone with USB debugging on. Check it's connected with
  `& "$env:ANDROID_HOME\platform-tools\adb.exe" devices`.

Android Studio is optional. VS Code with the Kotlin extension works fine.

## Build, test and run

All commands run from the repo root in PowerShell.

| What | Command |
|---|---|
| Build, unit tests and lint check (one command) | `.\gradlew.bat assembleDebug test ktlintCheck` |
| Install on the connected phone | `.\gradlew.bat installDebug` |
| Launch the app | `& "$env:ANDROID_HOME\platform-tools\adb.exe" shell am start -n ca.yashjani.ember/.MainActivity` |
| Instrumented tests (on the phone) | `.\gradlew.bat connectedDebugAndroidTest` |
| Auto-format Kotlin | `.\gradlew.bat ktlintFormat` |
| Android Lint report | `.\gradlew.bat lintDebug` |

## Project layout

A single `app` module, organised by package (see plan §3):

```
app/src/main/java/ca/yashjani/ember/
  core/designsystem/   theme + shared components
  data/db/             Room entities, DAOs, SQLCipher key handling
  di/                  Hilt modules
  feature/             one package per screen (home, history, logs, profile, ...)
  navigation/          bottom bar + type-safe routes
```

Room schemas are exported to `app/schemas/` and committed, so migrations can be tested.

## Privacy notes

- The database is encrypted with SQLCipher. Its passphrase is random, wrapped by an
  Android Keystore key, and stored in `noBackupFilesDir`.
- Android auto-backup and device-to-device transfer are disabled. Encrypted Google Drive backup
  (Phase 9) will be the only backup path.
