# Ember — Intermittent Fasting Tracker (Android)

Build plan, ready for execution in a Claude Code session in VS Code.
App name: **Ember**, application id `ca.yashjani.ember`.

---

## 0. How to use this plan (instructions for the coding agent)

- Read this whole file before writing any code.
- Work **one phase at a time**, in order. At the end of each phase: build, run tests, install on the device, and stop for review against that phase's **Done when** list. Do not start the next phase until the owner says go.
- Keep changes surgical. No features beyond this plan without asking. Prefer simple, boring solutions.
- When something fails, read the full build log / logcat before changing anything. State the cause before the fix.
- Use the **latest stable** versions of every library at build time (check the official release pages); do not pin versions from memory.
- Dev machine: **Windows 11 + VS Code**, JDK 17+, Android SDK command-line tools, a physical Android phone over USB/wireless adb. Android Studio is optional (useful for the layout inspector and emulator).

---

## 1. Product summary

A personal-first Android app where **fasting is the star**. A big, beautiful timer fills a ring; as it fills, the user unlocks detailed, accurate "stage cards" explaining exactly what their body is doing. Streaks, milestones, levels and badges keep it motivating. Weight, BMI, glucose and blood pressure are **optional, quiet logs** — no reminders, no pressure.

**Decisions already made (do not revisit):**

| Area | Decision |
|---|---|
| Platform | Android only, native **Kotlin + Jetpack Compose** (iOS later as a separate app) |
| Data | Local on device (encrypted), with periodic backup to the user's own **Google Drive** |
| Visual style | **Playful**: bright colours, badges, celebration moments — at top-tier, big-studio polish |
| Home screen | **Widget** with timer + one-tap quick start. **No** ongoing notification |
| Rewards | Streak badges + milestone badges + a level that grows over time |
| Stage cards | Friendly science, **very detailed and accurate**, headline + expandable "Go deeper" |
| Health logs | Weight, BMI, glucose, blood pressure. Manual entry **and** Health Connect sync. **No log reminders** |
| Onboarding | Chatty, one question per screen, smooth animations (Duolingo-like feel), then a guided tour |
| Compliance | Privacy-first build, ready for a possible public launch later |

**Explicitly out of scope:** meal notes, log reminders, ongoing fasting notification, accounts/servers, analytics/ads SDKs, iOS.

---

## 2. Feature list

### Fasting core
1. **Fasting timer** — large animated progress ring, elapsed + remaining time, current stage label, start/stop.
2. **Preset schedules** — 13:11, 14:10, 16:8, 18:6, 20:4, OMAD (23:1), 36h. Alerts when the eating window opens and closes.
3. **Custom schedule builder** — pick fasting length and preferred start time per day of week (handles shift work, e.g. different start times on different days).
4. **End early** — stop anytime; the fast is saved with its real duration and still counts toward totals/XP. Streak rules in §6.
5. **Edit / backdate** — fix start or end time if the user forgot to tap (common real-world need).
6. **Fasting stages guide** — stage cards unlock as hours pass (§5), with a gentle celebration when a new stage is reached.
7. **Long-fast check-in** — at 24h (and every 12h after), a gentle prompt: drink water, check how you feel, it's fine to stop. Includes a one-tap "End fast".

### Motivation
8. **History** — calendar heat-map, list of fasts with durations, current & best streak.
9. **Streaks, milestones, levels, badges** (§6).
10. **Goals** — e.g. weekly fasting hours target, fasts per week, target weight (optional). Animated fill-up progress.
11. **Weekly recap** — every Sunday evening, a notification opens a shareable-looking recap card: hours fasted, longest fast, streak, badges earned, goal progress, optional weight trend.

### Health logs (optional, low-key)
12. **Weight + BMI** — log weight; height set once; BMI computed and shown (informational, no judgement copy).
13. **Glucose** — value (mmol/L default, mg/dL toggle), context tag (fasting / before meal / after meal / other).
14. **Blood pressure** — systolic/diastolic, optional pulse.
15. **Health Connect sync** — read & write weight, height, blood glucose, blood pressure. Manual entries are written to Health Connect if enabled; external readings appear automatically.
16. **Trend charts** — weight, glucose, BP over time, with fasting periods shown as shaded bands behind the line so patterns are visible.

### Platform & privacy
17. **Home screen widget** — ring + elapsed time; one tap to start/stop a fast without opening the app.
18. **App lock** — fingerprint/face or device PIN on open (BiometricPrompt with device-credential fallback), optional.
19. **Google Drive backup** — encrypted backup to the app's private Drive folder; automatic weekly + manual "Back up now"; restore on new install.
20. **Export** — CSV files (fasts, weight, glucose, BP) via the share sheet, openable in Excel/Sheets.
21. **Delete all data** — one clear, confirmed action (also deletes Drive backup if the user chooses).

### First run
22. **Chatty onboarding** (§8) + **guided tour** with spotlight coach marks on the real home screen.

---

## 3. Tech stack

| Concern | Choice |
|---|---|
| Language/UI | Kotlin, Jetpack Compose, Material 3 (custom theme, **not** dynamic colour) |
| Architecture | Single-activity, MVVM + unidirectional data flow, `StateFlow`, Navigation Compose (type-safe routes) |
| DI | Hilt |
| Database | Room, encrypted with **SQLCipher** (key stored via Android Keystore) |
| Settings | DataStore (Preferences) |
| Background | WorkManager (backup, weekly recap, widget refresh); AlarmManager for schedule alerts |
| Widget | Jetpack **Glance** (embed `AndroidRemoteViews` + `Chronometer` for a live-ticking time) |
| Health | **Health Connect** client SDK |
| Drive backup | Google Identity (Credential Manager + `AuthorizationClient`) with scope `drive.appdata`; Drive REST v3 |
| Charts | Vico (Compose charts) |
| Animation | Compose animation APIs + Lottie for celebration moments |
| Biometrics | `androidx.biometric` |
| Testing | JUnit, Turbine, Room in-memory tests, Compose UI tests for critical flows |
| Build | Gradle Kotlin DSL + version catalog; minSdk **28**, target/compile = latest stable |

Module layout (keep it a single app module with packages; split later only if needed):

```
app/
  core/        designsystem/, util/, time/
  data/        db/ (entities, DAOs), repo/, healthconnect/, backup/, export/
  domain/      fasting/ (state machine, stages, schedules), rewards/, goals/
  feature/     onboarding/, home/, stages/, history/, logs/, goals/, recap/, settings/
  widget/
  work/        workers + alarm receivers + boot receiver
```

---

## 4. Data model (Room)

- `Fast(id, startAt: Instant, endAt: Instant?, targetMinutes: Int, scheduleId: Long?, endedEarly: Boolean, note: String?)`
- `Schedule(id, name, fastMinutes, isPreset, perDayStartTimes: JSON  // day-of-week → LocalTime?)`
- `WeightEntry(id, at, kg: Double, source: MANUAL|HEALTH_CONNECT, hcRecordId?)`
- `GlucoseEntry(id, at, mmolL: Double, context, source, hcRecordId?)`
- `BpEntry(id, at, systolic, diastolic, pulse?, source, hcRecordId?)`
- `BadgeUnlock(badgeId, unlockedAt)`
- `Goal(id, type: WEEKLY_HOURS|FASTS_PER_WEEK|TARGET_WEIGHT, target: Double, active)`
- DataStore: height, units, active schedule, onboarding/tour flags, app-lock on/off, Health Connect on/off, backup settings, last backup time.

Store everything in UTC `Instant`; render in the device time zone. Handle DST and time-zone changes correctly (a fast that crosses a DST change still shows the true elapsed hours).

Only one active fast at a time (`endAt == null`), enforced in the repository.

---

## 5. Fasting stages content — "friendly science, very detailed"

Each card has: **hour marker**, **headline**, **2–3 sentence summary**, **"Go deeper"** (detailed mechanism: hormones, enzymes, substrates, rough numbers), **"What you might feel"**, and **sources**. Always show the footer: *"Timing varies a lot between people — sleep, activity, your last meal and metabolic health all shift these windows. Educational only, not medical advice."*

Draft outline for the agent to expand into final copy. Accuracy matters more than drama: never overstate (especially autophagy and "detox" claims — avoid "detox" entirely).

| Stage | Hours | Headline | Go-deeper content to cover |
|---|---|---|---|
| 1. Fed | 0–4 | Still digesting | Blood glucose rises; pancreatic β-cells release insulin; GLUT4 transporters move to muscle/fat cell surfaces; liver and muscle store glucose as glycogen (glycogenesis); excess carbs can feed de novo lipogenesis; mTOR (growth signalling) active. |
| 2. Post-absorptive | 4–8 | Switching to reserves | Insulin falls, glucagon rises (α-cells); liver breaks down glycogen (glycogen phosphorylase) to hold blood sugar steady; fat cells start releasing fatty acids (lipolysis via ATGL and hormone-sensitive lipase), no longer suppressed by insulin. |
| 3. Glycogen drawdown | 8–12 | Running on stored sugar | Liver holds roughly ~100 g of glycogen and it's steadily used; muscle glycogen serves muscle only (no glucose-6-phosphatase). **Gluconeogenesis** ramps up: liver makes new glucose from lactate (Cori cycle), alanine (glucose–alanine cycle) and glycerol from fat breakdown; key enzymes PEPCK, fructose-1,6-bisphosphatase, glucose-6-phosphatase. |
| 4. Metabolic switch begins | 12–16 | Fat becomes the main fuel | More fatty acids oxidised in mitochondria (β-oxidation → acetyl-CoA); liver begins **ketogenesis** (HMG-CoA synthase) producing β-hydroxybutyrate and acetoacetate; blood ketones start rising but are still low. Explain the "metabolic switch" concept with appropriate hedging. |
| 5. Gluconeogenesis + rising ketones | 16–24 | Your liver is making its own sugar | Gluconeogenesis supplies a growing share of glucose as glycogen dwindles; ketones keep climbing; AMPK (energy-sensor) activity up, insulin/mTOR signalling down. **Autophagy**: explain what it is (cellular recycling), and say honestly that strong evidence for its timing comes mostly from animal studies and human timing isn't well established. |
| 6. Ketosis deepens | 24–36 | Brain starts using ketones | Liver glycogen largely depleted (estimates vary, roughly 24–36 h); ketones higher; brain begins taking up ketones via MCT transporters, sparing glucose; growth hormone secretion increases in fasting studies (helps preserve protein); electrolyte notes (sodium, potassium, magnesium). Long-fast check-in fires here. |
| 7. Extended fast | 36–48+ | Extended territory | Ketones continue rising over days; the body increasingly spares protein (classic starvation physiology, Cahill). Content stays factual and **cautionary**: extended fasts should be discussed with a doctor, especially with diabetes, medications, pregnancy, or any history of disordered eating. No encouragement to go longer. |

Seed reference list (agent must verify each and cite precisely): Cahill, "Fuel metabolism in starvation" (Annu Rev Nutr, 2006); Anton et al., "Flipping the Metabolic Switch" (Obesity, 2018); de Cabo & Mattson, "Effects of Intermittent Fasting on Health, Aging, and Disease" (NEJM, 2019); standard biochemistry texts (e.g. Lehninger) for enzyme pathways. Stage content lives in a versioned JSON/Kotlin resource so it can be revised without code changes.

Illustrations: one simple, playful vector illustration per stage (consistent style; original artwork, no stock characters).

---

## 6. Rewards system

**Streak** = consecutive calendar days that end a fast meeting ≥ 80% of its target. Ending early below 80% doesn't break total-hours progress but doesn't extend the streak. One "freeze" earned per 7-day streak (protects one missed day) — keeps it kind.

**XP** = 10 XP per fasted hour (partial hours prorated) + bonus for hitting the target. **Level curve**: XP for level n = 100 × n^1.5 (tune so level 5 ≈ 2 weeks of 16:8). Level names follow a fire theme matching the name: Spark → Flicker → Flame → Blaze → Bonfire → Inferno → Phoenix…

**Badges** (initial set):
- Streaks: 3, 7, 14, 30, 60, 100 days
- Milestones: first fast; first 16h; first 18h; first 20h; first 24h; 100 / 500 / 1000 total hours; 10 / 50 / 100 fasts
- Habits: 4 weeks hitting weekly goal; Early bird (fast ended before 9 am ×10); Comeback (new streak after a break — positive framing)
- Logs (opt-in, low-key): first weight logged; 4 weeks of weight entries

No badge rewards fasting beyond 24h more than any other, to avoid nudging toward risky extended fasts.

Unlock moment: full-screen confetti/Lottie + haptic, dismissible, never blocks the timer.

---

## 7. Design direction — "big-studio playful"

- **Personality:** warm, energetic, encouraging; never preachy, never body-shaming.
- **Palette:** ember-orange primary, sunshine yellow, coral, deep plum for text/contrast, a cool mint accent for "logged/success". Full light and dark themes (dark = warm charcoal, not pure black). All text meets WCAG AA contrast.
- **Type:** rounded display face (e.g. Fredoka or Nunito) for numbers/headlines; clean sans (e.g. Inter) for body. Huge, tabular-figure timer digits.
- **Shapes:** generous rounded corners, soft shadows, chunky tappable cards.
- **Motion:** ring fills with a gradient sweep; stage transitions with a subtle glow pulse; shared-element transitions from timer → stage card; spring physics on buttons; respect "remove animations" accessibility setting.
- **Haptics:** start/stop fast, stage reached, badge unlocked.
- **Empty states:** illustrated and friendly for history, logs and charts.
- **Accessibility:** TalkBack labels on the ring ("14 hours 20 minutes of 16, Stage 4"), font scaling to 200% without clipping, 48dp touch targets.
- **Screens:** Home (timer + current stage + quick stats), Stages (timeline of all cards, locked/unlocked), History (calendar + list), Logs (tabs: Weight · Glucose · BP + charts), Goals, Badges & Level, Weekly Recap, Settings (schedules, Health Connect, backup, export, app lock, privacy, delete data, about/sources).
- Navigation: bottom bar — Home · History · Logs · Profile (badges, goals, settings).

Before building screens, produce a small **design-system file** (colors, type scale, spacing, shapes, components: ProgressRing, StageCard, BadgeTile, StatChip, PrimaryButton, LogEntrySheet) and a static preview screen for review.

---

## 8. Onboarding & tour

**Chatty onboarding — one question per screen, animated transitions, progress dots, skip-able where sensible:**
1. Hi! Animated mascot-free logo moment. "Let's set up your fasting rhythm."
2. "What should we call you?" (optional)
3. "Have you fasted before?" (New / A bit / Experienced) → tunes default schedule suggestion
4. "Pick your rhythm" — preset cards with plain-language explanation, or "Build my own"
5. "When do you usually start fasting?" — time picker (per-day option for shift workers)
6. **Safety check** (gentle, not a gate): pregnant/breastfeeding, diabetes or blood-sugar medication, history of eating disorders, under 18 → if any, show a kind note recommending they talk to a doctor first; let them continue.
7. "Want to track anything else?" — toggles: weight, glucose, blood pressure (all off by default)
8. If weight on → height + units
9. "Set a weekly goal?" — suggested from schedule, editable, skip-able
10. Permissions, each with a one-line why: notifications (window alerts), exact alarms, Health Connect (only if a log was enabled)
11. "Back up to Google Drive?" — Connect now / Later
12. "App lock?" — On / Later
13. Celebration: "You're all set" → lands on Home

**Guided tour (first Home visit):** spotlight coach marks with dimmed background, 5 steps — the ring & start button · current stage card · history tab · logs tab · "add the widget" tip (with Android's pin-widget request). Replayable from Settings.

---

## 9. Notifications & background behaviour

- Channels: **Eating window** (open/close alerts), **Check-ins** (long-fast), **Weekly recap**, **Backup** (only on failure).
- Window alerts via AlarmManager exact alarms (`SCHEDULE_EXACT_ALARM`, graceful fallback to inexact if not granted). Reschedule on boot, time change and time-zone change.
- No ongoing/foreground notification during a fast (decided).
- Widget refresh: on any fast state change + periodic WorkManager refresh (~15 min) for the ring; elapsed time ticks live via `Chronometer`.
- Weekly recap: WorkManager, Sunday ~6 pm local.
- Backup: WorkManager weekly, unmetered network + charging preferred.

---

## 10. Privacy, security & compliance

Built privacy-first so a public launch later doesn't need a rewrite. *Not legal advice — have a lawyer review before any public release.*

**Build-time requirements (do these now):**
- Encrypted database (SQLCipher, key in Android Keystore). Disable Android auto-backup of the DB (`android:allowBackup="false"` or exclusion rules) — Drive backup is the only backup path.
- Drive backup file encrypted before upload; stored in `appDataFolder` (not visible in the user's Drive file list, only this app can read it).
- **No** analytics, crash-reporting, ads, or any third-party SDK that transmits data. Network calls only to Google Drive, and only when the user enabled it.
- Per-data-type consent: health logs and Health Connect permissions requested only when the user turns that log on.
- Export and delete-all available at all times.
- App lock optional; screen content hidden in Recents when lock is on (`FLAG_SECURE` on sensitive screens).
- **No diagnostic interpretation** of glucose or BP (no "your blood pressure is high" alerts, no risk scores). Logs and charts only. This keeps the app clear of medical-device territory (Health Canada / FDA software-as-a-medical-device rules).
- Persistent "Educational, not medical advice" disclaimer on stage content; safety copy around long fasts.
- Draft in-app privacy policy (plain language) describing exactly the above.

**Regulatory landscape to verify before a public launch:**
- **HIPAA** generally applies to healthcare providers, insurers and their business associates — a consumer app used directly by individuals usually isn't covered. Verify.
- **Canada:** PIPEDA (federal private-sector privacy law) for commercial distribution; Ontario's PHIPA mainly covers health information custodians.
- **US:** FTC Health Breach Notification Rule (applies to many health apps), FTC Act on deceptive privacy claims; state laws such as Washington's My Health My Data Act.
- **EU/UK** if distributed there: GDPR — health data is special-category data.
- **Google Play:** Health apps policy, Health Connect permission declarations (justify each data type), Data safety form, privacy policy URL, sensitive permissions (exact alarms) review.

For personal use (sideloaded or Play internal testing), the Google OAuth consent screen can stay in "Testing" with the owner as a test user; verification is only needed for a public launch.

---

## 11. Phased build plan

Each phase ends with: `gradlew assembleDebug test` passing, app installed on the phone, owner review.

**Phase 0 — Project setup**
Gradle (Kotlin DSL, version catalog), Hilt, Compose, Room+SQLCipher, DataStore, navigation skeleton with bottom bar and placeholder screens, ktlint/detekt, `.gitignore`, README with build/run steps, GitHub repo.
*Done when:* app installs and navigates between empty tabs; CI-free local build in one command.

**Phase 1 — Design system**
Theme (light/dark), typography, colours, shapes, core components, a "Design system" preview screen.
*Done when:* owner signs off on look & feel from the preview screen on device.

**Phase 2 — Fasting engine + Home timer**
Fast state machine (idle → fasting → ended), repository, presets, start/stop/end early/edit, animated ProgressRing, elapsed/remaining, survives process death and reboot.
*Done when:* unit tests cover state transitions, early end, editing, DST crossing; a fast started, app killed, phone rebooted → timer still correct.

**Phase 3 — Stages**
Stage content resource (full, detailed, sourced copy per §5), current-stage card on Home, Stages timeline screen, unlock celebration, Go deeper expansion, illustrations.
*Done when:* stage boundaries tested; all copy reviewed by owner; sources listed in-app.

**Phase 4 — Schedules & alerts**
Custom schedule builder, AlarmManager window alerts, boot/time-change rescheduling, long-fast check-ins.
*Done when:* alerts fire on time on device (including after reboot); denying exact-alarm permission degrades gracefully.

**Phase 5 — History, streaks, levels, badges, goals**
Calendar heat-map, fast list, streak/freeze logic, XP/levels, badge engine + unlock moments, Goals screen.
*Done when:* unit tests for streak edge cases (midnight-spanning fasts, early ends, freezes) and XP; badges unlock correctly from seeded test data.

**Phase 6 — Widget**
Glance widget with ring + live time + one-tap start/stop; pin-widget prompt.
*Done when:* starting/stopping from the widget updates app and widget within seconds; widget survives reboot.

**Phase 7 — Health logs + Health Connect + charts**
Weight/BMI, glucose, BP entry sheets; Health Connect read/write with change tokens for incremental sync and de-duplication; Vico charts with fasting bands.
*Done when:* manual entry appears in Health Connect and vice versa without duplicates; charts render with real data and empty states.

**Phase 8 — Onboarding & tour**
Full chatty flow (§8), safety check, permissions, coach-mark tour, replay from Settings.
*Done when:* fresh install → onboarding → tour → Home works end-to-end; every step skip-able/back-navigable; state persists if interrupted.

**Phase 9 — Privacy, backup, export, lock**
Drive backup/restore (encrypted, appDataFolder), CSV export, delete-all, app lock, FLAG_SECURE, privacy policy screen, disclaimers.
*Done when:* backup → uninstall → reinstall → restore recovers everything; exported CSVs open in a spreadsheet; delete-all leaves no data locally (and on Drive if chosen).

**Phase 10 — Weekly recap + polish**
Sunday recap notification + recap card; motion polish, haptics, accessibility pass (TalkBack, 200% font), dark mode pass, performance check (cold start, jank), app icon and splash.
*Done when:* accessibility checklist passes; no dropped frames on ring animation; owner final review.

---

## 12. Testing checklist (cumulative)

- Fast engine: start/stop, end early, edit times, overlapping prevention, DST and time-zone change, reboot.
- Stages: correct stage at every boundary hour.
- Rewards: streak across midnight, freezes, early-end rules, XP rounding, badge triggers fire once.
- Alerts: scheduled, rescheduled after boot/time change, cancelled when schedule changes.
- Health Connect: permission denied/revoked, de-dup, unit conversion (mg/dL ↔ mmol/L: ÷ 18.016).
- Backup: no network, auth expired, restore onto newer app version (Room migrations tested).
- Security: DB unreadable without key; nothing logged to logcat containing health data in release builds.

---

## 13. Later (not now)

iOS version with Apple Health (separate app; build/distribution via a cloud build service + Apple Developer account), Wear OS tile, home-screen widget variants, localisation, public Play Store launch (after the §10 review).
