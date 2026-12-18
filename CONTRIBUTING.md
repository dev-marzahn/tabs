# Contributing

## Prerequisites

- **JDK 25** (Eclipse Temurin `25.0.5+8`, the version CI uses). Gradle needs JDK 21 or newer to close the Catalogue downloader's HTTP client. The app and shared modules target Java 11 bytecode (`JvmLevel` in `build-logic`).
- **Android SDK** with its path in `local.properties` (`sdk.dir=...`, untracked). The project targets Android 8.0 (`minSdk` 26) and compiles against `compileSdk` 37.

### API 26 emulator (`Tabs_API_26`)

Minimum-SDK testing uses an Android 8.0 (API 26) emulator with Google APIs. To create it on an Apple Silicon Mac (use `x86_64` instead of `arm64-v8a` on x86_64 hosts):

```sh
sdkmanager "platform-tools" "emulator" "system-images;android-26;google_apis;arm64-v8a"
avdmanager create avd \
  --name Tabs_API_26 \
  --package "system-images;android-26;google_apis;arm64-v8a" \
  --device pixel_6
```

Boot it with:

```sh
emulator -avd Tabs_API_26 -read-only -gpu host -no-snapshot-save
```

## Running the app

Build and install the debug APK on a connected device or running emulator:

```sh
./gradlew :androidApp:assembleDebug
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

Launch `dev.marzahn.tabs.debug`. The debug build uses the `.debug` application ID suffix so it installs alongside a release build (`dev.marzahn.tabs`).

Tabs is local-only: it has no account, no server, and no `INTERNET` permission. User data stays on the phone apart from Android's device backup (`allowBackup="true"`) and backup files the user explicitly saves.

The app version is `tabs.version` in `gradle.properties` (`MAJOR.MINOR.PATCH`, with minor and patch in `0..99`). `AppVersion` in `build-logic` turns it into `versionCode = (major * 100 + minor) * 100 + patch`.

## Modules and boundaries

Every module lives under its own package root below `dev.marzahn.tabs`:

- **`sharedLogic`** (`dev.marzahn.tabs.logic`): Kotlin Multiplatform library (Android target, with shared code placed in `commonMain` so iOS can follow later). Domain types, Schedule and Dose rules, the Room database and repositories, and platform seam interfaces (such as `ReminderScheduler`) go here. It must not depend on Compose or Android UI. A feature's Room entities and DAOs stay internal to its package; other code reads and writes through repositories and domain types.
- **`sharedUI`** (`dev.marzahn.tabs.ui`): Kotlin Multiplatform library with Compose Multiplatform, Material 3 Expressive, Navigation 3, and `composeResources`. One package per screen (`home`, `addmedication`, `dose`, `firstrun`), each holding its screen composables and Koin module, registered in `ui/di/UiModule.kt`. Navigation routes live in `ui/navigation/TabsRoute.kt`; theme code goes in `ui/theme/`. Depends on `sharedLogic`, never on `androidApp`.
- **`androidApp`** (`dev.marzahn.tabs.android`): Android application entry point (`MainActivity`, `TabsApplication`), Koin start-up (`android/di/AndroidAppModule.kt`), and the manifest. Android-specific platform code — alarms, broadcast receivers, notifications, and implementations of the platform seams declared in `sharedLogic` — goes here and is bound in Koin.
- **`build-logic`**: Included Gradle build containing convention plugins (`tabs.kmp-library`, `tabs.android-app`, `tabs.compose`, `tabs.koin`, `tabs.room`, `tabs.serialization`, `tabs.detekt`). Shared settings — SDK levels, JVM 11 target, warnings as errors, JUnit Platform, Android lint, detekt, and the no-`INTERNET` manifest check — live here once.

## Dependency injection

Tabs uses Koin, with one module per layer:

- The logic layer's Koin module goes in `sharedLogic` as `logicModule` (`dev.marzahn.tabs.logic.di`).
- The UI layer's Koin module is `uiModule` in `sharedUI` (`dev.marzahn.tabs.ui.di`), which includes each screen's Koin module.
- The Android entry-point module is `androidAppModule` in `androidApp` (`dev.marzahn.tabs.android.di`), which includes `uiModule`, and includes `logicModule` and Android platform bindings as they are added.

`TabsApplication` starts Koin with `androidContext` and `androidAppModule`. `sharedUI` applies the Koin compiler plugin (`tabs.koin`) with `compileSafety = false`, because the plugin cannot yet follow modules across Gradle module boundaries; `AndroidAppModuleTest` checks the assembled graph with `verify()`.

## Catalogue

`./gradlew :sharedLogic:generateCatalogue` produces `sharedLogic/build/generated/catalogue/catalogue.tsv`. Android builds run it automatically. Never commit a release archive or the generated file.

- By default it uses made-up XML from `sharedLogic/src/catalogueFixture` without contacting TRUD. The JVM search tests always use that fixture.
- To build from a local weekly dm+d ZIP, run `./gradlew :androidApp:assembleDebug -PdmdZip=/path/to/release.zip`. This takes precedence over a key.
- For a release, expose the `TRUD_API_KEY` GitHub secret as the environment variable `TRUD_API_KEY` only to the trusted build step. The account must subscribe to NHSBSA dm+d (item 24). The build fetches the latest archive, checks SHA-256 and reports its filename, release name, date, entry count and generated bytes. A failed fetch fails the build. Never pass the key on the command line or enable HTTP tracing.

The generator in `build-logic` joins the weekly XML by identifier but writes only the name, optional literal strength, form and distinct pack sizes with units. Android and JVM share a classpath resource reader in `sharedLogic/src/jvmCommon`. Resolve the Catalogue off the UI thread: its first resolution reads the file and prepares the search strings. Koin keeps one instance.

## Storage

Persistence uses Room (`tabs.room`) on the bundled SQLite driver (`androidx.sqlite:sqlite-bundled`) in `sharedLogic`, so SQLite behaviour is identical across Android 8+ devices.

- Exported Room schemas go in `sharedLogic/schemas/` (configured by `tabs.room`).
- Every schema change bumps the database version, keeps the exported schema, and adds a tested migration. Never use `fallbackToDestructiveMigration`: a Medication, Schedule, Intake, or Stock must not be lost on an update or crash.
- Multi-row writes run in a single transaction so a crash leaves the state cleanly before or after the write.
- Every `Amount` is stored and represented as an exact value, never a floating-point number. Tabs never calculates, suggests, or changes an Amount.

## Strings

Every string shown in the UI is a Compose resource in `sharedUI/src/commonMain/composeResources/values/`, split by screen (`strings_home.xml`, `strings_addmedication.xml`, `strings_dose.xml`, `strings_firstrun.xml`), generated into `dev.marzahn.tabs.ui.resources.Res`.

- Use plural resources and format placeholders rather than concatenating fragments, so strings stay translatable without code changes.
- Only Android-manifest resources (such as the launcher label) live in `androidApp/src/main/res/values/strings.xml`.

## Reminders and alarms

Schedule Reminders on Android with `AlarmManager.setAlarmClock()` using `SCHEDULE_EXACT_ALARM`, so a Dose's Reminder fires at its set minute, including in Doze.

- Never declare `USE_EXACT_ALARM` (reserved for alarm and calendar apps on Google Play) and never ask for a battery-optimisation exemption.
- First run must ask for notification permission (`POST_NOTIFICATIONS` on Android 13+) and "Alarms & reminders" access (`SCHEDULE_EXACT_ALARM` where Android requires user approval). If exact alarms are denied, Reminders fall back to inexact alarms and the app explains why.
- Reschedule alarms after a device reboot (`RECEIVE_BOOT_COMPLETED`), an app update (`MY_PACKAGE_REPLACED`), and a time or time-zone change (`TIME_SET`, `TIMEZONE_CHANGED`).
- On an emulator, inspect alarms with `adb shell cmd alarm`, test firing by advancing the emulator clock, and test Doze with `adb shell dumpsys deviceidle force-idle`.

## Privacy and logging

User health data must never leak out of the app:

- **Never log a Medication name**, strength, Amount, Schedule, Intake, or any other user-entered medication detail — not in Logcat, exception messages, crash logs, or test output.
- **Lock-screen privacy**: Reminder notifications are private, with a public version that names no Medication; names show on the lock screen only when the user turns that on.
- **No network access**: no `INTERNET` permission and no networking libraries. `verifyNoInternetPermission*` (wired by `build-logic` into `check` for every Android and KMP library variant) fails the build if `android.permission.INTERNET` appears in a merged manifest.

## Versions

All library versions, plugin versions, and Android SDK levels are pinned in one place: `gradle/libs.versions.toml`. Build scripts reference the version catalog (`libs.*`) and `build-logic` reads from it directly.

- The Gradle wrapper version is pinned in `gradle/wrapper/gradle-wrapper.properties`.
- The app version is pinned in `gradle.properties` (`tabs.version`).
- Dependencies stay on the latest stable release, with these pinned exceptions:
  - **Kotlin** (`2.4.20`): newest release supported by the Koin compiler plugin without compiler warnings.
  - **detekt** (`2.0.0-alpha.6`) and **compose-rules** (`0.6.8`): pre-release required for current Kotlin support.
  - **Compose Material 3** (`1.12.0-alpha03`): matched to the Compose Multiplatform release line in use.
  - **`androidx-sqlite`**: kept on the line Room is built against.

Gradle runs with a 4 GB heap (`org.gradle.jvmargs=-Xmx4g` in `gradle.properties`) for Android and multiplatform compilation.

## Checks

Run the full check suite from the repository root:

```sh
./gradlew check
```

This compiles every module, runs all unit tests (including `build-logic`'s tests and `sharedUI`'s `commonTest` on JUnit Platform), runs Android lint (`config/lint.xml`), runs detekt with Compose rules (`config/detekt/detekt.yml`), and runs `verifyNoInternetPermission*` on every merged manifest. Warnings are treated as errors in Kotlin compilation, Android lint, and detekt.

- `config/detekt/detekt.yml` enables warnings as errors, allows PascalCase for `@Composable` functions, excludes `@Dao`/`@Database` and test sources from `TooManyFunctions`, and forbids Material 2 imports.
- `config/lint.xml` ignores upstream version-update checks (`GradleDependency`, `NewerVersionAvailable`, `AndroidGradlePluginVersion`) so external releases do not break builds, and ignores `RestrictedApi` in generated KSP code. `androidApp/build.gradle.kts` also disables `ChromeOsAbiSupport` and `MissingApplicationIcon` until the app icon is added.

During development, run the narrowest task first — for example `./gradlew :sharedUI:testAndroidHostTest`, `./gradlew :androidApp:testDebugUnitTest`, or `./gradlew :androidApp:detekt` — and run `./gradlew check` before finishing.

## CI

GitHub Actions runs `.github/workflows/ci.yml` on every pull request to `main` and on every push to `main`. It sets up the JDK and Gradle with caching (`gradle/actions/setup-gradle`) and runs `./gradlew check`.

Every third-party GitHub Action is pinned to a full commit SHA, and `.github/dependabot.yml` checks for weekly updates.
