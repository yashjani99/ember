# Ember

A privacy-first intermittent fasting tracker for Android, built with Kotlin and Jetpack Compose.
Fasting is the star: a big timer ring, detailed and honest "stage cards" about what your body is
doing, plus streaks, levels and badges. Weight, glucose and blood pressure are optional, quiet logs.

All data stays on the device in an encrypted database. There are no accounts, servers, analytics or ads.

The full product and build plan is in [docs/PLAN.md](docs/PLAN.md).

> Educational only, not medical advice.

## Status

Done: Phases 0–6 and most of Phase 7 (see docs/PLAN.md §11).

- Design system, fasting engine + Home timer, sourced stage cards, schedules and alerts,
  history/streaks/levels/badges/goals, home-screen widget.
- Health logs (weight/BMI, glucose, blood pressure) with Health Connect sync and trend charts
  with fasting bands. A Health Connect settings toggle/permission screen is still to come.

Not started yet: Phase 8 (onboarding + tour), Phase 9 (settings screen, Drive backup, CSV
export, delete-all, app lock, privacy policy), Phase 10 (weekly recap, polish, splash).
The Settings tab is a placeholder; the recap and backup workers are no-op stubs.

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
