# Ember — notes for coding agents

- The build plan is [docs/PLAN.md](docs/PLAN.md). Read it before working. Do one phase at a time and stop for owner review at the end of each phase.
- Dev machine is Windows 11. Use `.\gradlew.bat`; `JAVA_HOME` must point to JDK 17+ (the `java` on PATH is Java 8).
- Phase gate: `.\gradlew.bat assembleDebug test ktlintCheck`, then `installDebug` on the phone.
- Versions live in `gradle/libs.versions.toml`. When adding a library, look up its latest stable version in the Google Maven / Maven Central metadata; don't pick a version from memory.
- AGP 9 has built-in Kotlin: don't apply `org.jetbrains.kotlin.android`.
- detekt is deferred: no stable release supports Kotlin 2.5 (as of 2026-12). Re-check before Phase 10.
- No analytics, crash reporting, ads or any SDK that sends data off the device (plan §10).
