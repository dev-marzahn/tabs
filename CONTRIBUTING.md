# Contributing

## Running the app

Use JDK 25 (CI uses Temurin) and install Android SDK Platform 37.1 (`platforms;android-37.1`) and Platform-Tools. Set `sdk.dir` in an untracked `local.properties` at the repository root to the path of your Android SDK. Run the Gradle 9.9.4 wrapper from the repository root.

```sh
./gradlew :androidApp:assembleDebug
```

Install `androidApp/build/outputs/apk/debug/androidApp-debug.apk` on a device or emulator and launch `dev.marzahn.tabs.debug`. The `.debug` suffix lets you keep the release app (`dev.marzahn.tabs`) installed alongside it.

You can also build and run it with the [Kotlin Toolchain](#building-with-the-kotlin-toolchain).

Test on the [oldest supported Android version](README.md) as well as a recent one.

## Building with the Kotlin Toolchain

The `kotlin` script in the repository root builds, runs and tests Tabs without Gradle, with [this fork of the Kotlin Toolchain](https://github.com/dev-marzahn/kotlin-toolchain). It downloads the toolchain, and a JDK 25 unless `JAVA_HOME` is one. It doesn't read `local.properties`. Set `ANDROID_HOME` to the path of your Android SDK if that isn't the default: `~/Library/Android/sdk` on macOS, `~/Android/Sdk` on Linux or `%LOCALAPPDATA%\Android\Sdk` on Windows. On Windows, run `kotlin.bat`.

| From the repository root | What it does |
| --- | --- |
| `./kotlin build` | Compiles every module with its unit tests and the [walk](#the-walk-through-the-shrunk-app), and builds the debug APK. A warning fails the build. |
| `./kotlin build -m androidApp -v smoke` | Builds another variant of the APK. `release` and `smoke` are shrunk. `smoke` is signed with the debug key, and `release` isn't signed. |
| `./kotlin run -m androidApp -d <serial>` | Installs the debug build on the emulator with that serial number, as `adb devices` prints it, and opens Tabs. |
| `./kotlin test` | Runs the unit tests: those in `test` for the JVM and for Android, those in `test@jvm` for the JVM, and `androidApp`'s on the debug build. |
| `./kotlin test -m androidApp -v release` | Runs `androidApp`'s unit tests on the release build. |
| `./kotlin test -m sharedLogic --include-classes '*MigrationTest'` | Runs the test classes that match the pattern. |

The APKs are in `build/tasks/_androidApp_buildAndroid<Variant>/`.

> [!WARNING]
> A debug build from the toolchain has the release's ID, `dev.marzahn.tabs`. Put it only on an emulator, never on a phone with the real app.

Releases and the device tests in `androidApp/androidTest` use Gradle.

Both builds read the same source folders, but each has its own files for modules and dependencies. When you change a dependency or a build setting, change it in both:

- **Gradle:** the module's `build.gradle.kts`, and the plugins in `build-logic`.
- **Kotlin Toolchain:** the module's `module.yaml`. Settings that all modules share are in `common.module-template.yaml`, and `project.yaml` lists the modules and the plugins.

## Modules and boundaries

- **`sharedLogic`** (`dev.marzahn.tabs.logic`): Keep domain types, Schedule and Dose rules, Room entities and repositories in this Kotlin Multiplatform library. Define platform interfaces such as `ReminderScheduler` here. Keep Compose and Android UI out. Keep DAOs inside `sharedLogic`: `sharedUI` and `androidApp` reach data only through its repositories and the classes built on them, such as `Doses`.
- **`sharedUI`** (`dev.marzahn.tabs.ui`): Build screens with Compose Multiplatform and Material 3. Keep each screen's composables and Koin module together, as in `ui/home/`. Define Navigation 3 routes in `ui/navigation/TabsRoute.kt` and the theme in `ui/theme/`. Depend on `sharedLogic`, never on `androidApp`.
- **`androidApp`** (`dev.marzahn.tabs.android`): Put Android entry points (`MainActivity`, `TabsApplication`), the manifest and platform implementations here, including alarms, broadcast receivers and notifications.
- **`smoke-test`** (`dev.marzahn.tabs.walk`): Keep the walk through the [shrunk app](#the-walk-through-the-shrunk-app) here. It drives Tabs from outside with UI Automator and uses no code from the other modules.
- **`plugins/catalogue`** and **`plugins/no-internet`**: These plugins for the Kotlin Toolchain contain the [Catalogue](#catalogue) generator and the [check for the `INTERNET` permission](#build-and-checks). Gradle compiles their `src/shared` and tests too, so keep the classes of both build tools out of them.
- **`build-logic`**: This included Gradle build contains the Gradle task that runs the Catalogue generator, and the `tabs.checks`, `tabs.folders`, `tabs.koin`, `tabs.room` and `tabs.serialization` plugins.

In `sharedLogic` and `sharedUI`, code for both platforms is in `src` and its tests in `test`. Both platforms run on Java, so `src` can use Java classes. Code for one platform is in `src@jvm` or `src@android`, and JVM tests are in `test@jvm`. `tabs.folders` maps these folders to Gradle's source sets.

In `androidApp`, unit tests are in `test`, device tests in `androidTest`, and fakes that both use in `test/shared`. `config/detekt/detekt.yml` lists the test folders, so add a new one there.

## Dependency injection

`TabsApplication` starts Koin with `androidContext` and `androidAppModule` (`android/di/AndroidAppModule.kt`), which includes `logicModule` from `sharedLogic` and `uiModule` from `sharedUI`. Register platform bindings in `androidAppModule`. Include each screen's module in `ui/di/UiModule.kt`.

In `sharedUI`, `tabs.koin` sets `compileSafety = false`. Check the assembled graph across Gradle modules with `verify()` in `AndroidAppModuleTest`.

## Catalogue

Android builds generate `catalogue.tsv` with the code in `plugins/catalogue/src/shared`. Gradle does it in `:sharedLogic:generateCatalogue`, and the Kotlin Toolchain (`./kotlin`) in the tasks of `plugins/catalogue/plugin.yaml`. Never commit the generated file or a dm+d archive.

- For a local weekly dm+d ZIP, pass `-PdmdZip=/path/to/release.zip` to Gradle, or set `DMD_ZIP` for the Kotlin Toolchain: `DMD_ZIP=/path/to/release.zip ./kotlin build`. This takes precedence over a TRUD key. A relative path starts at the repository root for Gradle, and at the folder you run the command in for the Kotlin Toolchain.
- For a download, set `TRUD_API_KEY` in the environment of either build. The account needs a subscription to NHSBSA dm+d (item 24). Each build fetches the latest archive and verifies its SHA-256. A [failed fetch](#failed-dmd-fetches) stops the build. Keep the key off the command line and disable HTTP tracing.
- With neither input, you get made-up data from `sharedLogic/catalogueFixture`. JVM search tests use this fixture regardless of your Android build inputs.

For the APKs that CI publishes, see [what happens without a TRUD key](#secrets). To see what a build holds, find the line that contains `Catalogue:` in its log. With the Kotlin Toolchain, the app's line is the one tagged `generateCatalogue@catalogue`. The one tagged `generateTestCatalogue@catalogue` is for the JVM tests. The line gives the number of entries, the file size and the dm+d release, or `fixture.zip` for made-up data. A local build prints this line only when it generates the Catalogue, not when its input is unchanged. To print it again with Gradle, run `./gradlew :sharedLogic:generateCatalogue --rerun` with the same `-PdmdZip` or `TRUD_API_KEY` input, if you used one.

The generator joins the weekly XML by identifier and writes the name, optional strength, form and distinct pack sizes with units. Android and JVM share the resource reader, `BundledCatalogue.kt`. Resolve the Catalogue off the UI thread: the first Koin resolution reads the file and prepares the search strings. Koin keeps one instance. `packSizesFor` goes through every entry on each call, so call it off the UI thread too, as `PackSizeFinder` does.

### Failed dm+d fetches

Look for `Cannot fetch dm+d:` in the build's log. The message never contains the key. If `TRUD_API_KEY` holds characters that no TRUD key has, the build stops before it contacts TRUD and the message says so. Any other failure reads `Cannot fetch dm+d: <step> failed: <reason>`:

| Step | Reasons |
| --- | --- |
| `asking TRUD for the latest release` | `HTTP 400` or `HTTP 401`: TRUD refuses the key. `HTTP 404`: the account has no dm+d subscription. For these three, the message also says what to fix. |
| `reading TRUD's answer` | The answer is not JSON, or the field named in the message is missing or unusable. |
| `downloading the archive` | `HTTP 404`: TRUD answers this for every download error, so it doesn't tell you the cause. `the archive does not match its archiveFileSha256`: the checksum failed. |

The first and last steps can also fail with another HTTP status, `timeout`, `network fault (<exception>)`, `cannot write the file (<exception>)` or the name of another exception.

## Storage

Use Room with the bundled SQLite driver in `sharedLogic`.

- For each change to what stored data can hold or mean, raise `TABS_DATABASE_VERSION` and add a migration. This includes a new form or day pattern: if the tables stay the same, leave the migration empty. Without a new version, an older Tabs can call a newer [backup file](GLOSSARY.md#backups) damaged instead of saying that it comes from a newer Tabs.
- Keep the schemas that `tabs.room` exports to `sharedLogic/schemas/` and test each migration. Never remove a migration or use `fallbackToDestructiveMigration`: older backup files go through the same migrations as an app update.
- Store what a backup file must carry in the database, because the file holds a copy of it. A Medication's own settings, such as the warning period in `LowStockSettings`, are part of its records. Keep app settings and Reminder state outside the database.
- Give a new table a numeric `id` primary key, because `RecordPageDao` and `RestoreBackupTest` order rows by it.
- For a new table, add its records to `RecordPageDao` and to the check in `DatabaseCopy.kt` that reads every record, so that Tabs refuses a backup file with an unreadable one. That check must also read a new column of an existing table.
- You don't need restore code for a new table: `replaceEveryRow` in `DatabaseReplacement.kt` replaces the rows of every table it finds in the database. It skips names that start with `sqlite_` or `room_`, so don't use those. Add a record to `recordEveryKindOfRecord` in `BackupHarness.kt`, because `RestoreBackupTest` fails if a table is empty.
- Don't regenerate the files in `sharedLogic/testResources@jvm/backup/`. `EarlierBackupFilesTest` uses them to check that older backup files still open with every record.
- Run every write from a screen, even of one row, in the `TransactionRunner` that Koin injects. A crash then can't leave a partial update. Once a restore has replaced the data, this `TransactionRunner` (`ScreenWrites`) also refuses writes from screens that show the old data, so that they can't end up in the restored data. Only answers from Reminder actions use another one, because `ReminderCoordinator` [keeps them out itself](#reminders-and-restoring-a-backup).
- If a tap's write or snooze can still be waiting when its screen closes, launch it with `launchTapToItsEnd`. It then runs to its end, but is refused once a restore has replaced the data that was on screen at the tap. Without it, `ScreenWrites` checks the data on screen when the write starts, which can already be the restored data.
- After a write that changes Doses, set the Reminders again, even if the screen that started the write closes. `runThenReschedule` runs a transaction and does this. If your write needs more than that, put the transaction and the call to `reschedule` or `tryReschedule` in `finishingWithoutCaller`, as `MedicationRepository.archive` does.
- Store each Amount as an exact value. Don't use floating point or calculate, suggest or change an Amount for the user.

### Device backup

Android's [device backup](GLOSSARY.md#backups) holds only what the rules in `androidApp/res/xml/` list:

- `files/device-backup/`, where `TabsBackupAgent` writes every record as a backup file without a password. It deletes the file when the backup ends. `TabsApplication` deletes one left by a backup that was stopped.
- The `tabs_app_lock` preferences, if that file exists.

Everything else stays on the phone: the live database file, first run's preferences, the Reminder state, the record of the last device restore, the [Reminder list](#reminders-before-the-first-unlock), and all of `noBackupFilesDir`, which holds the [choice to show names in Reminders](#privacy-and-logging), what the [low stock notification](#low-stock-notification) has told the user, temporary backup copies and the records of an unfinished save and a failed restore.

When you add something to store:

- **A record** goes in the database, so it is in the backup without a new rule. Follow the [Storage](#storage) rules for new tables.
- **A setting or a file** stays out until you list it. Leave it out if it describes this phone or if bringing it along could show more on the new phone than the user chose there. To bring it along, add an `<include>` to all three lists: `<cloud-backup>` and `<device-transfer>` in `device_backup.xml`, and the one list in `device_backup_before_android_12.xml`. Android never backs up files in `noBackupFilesDir`, even if you list them.
- **If no records are restored,** nothing else may be. Delete each listed setting or file in `TabsBackupAgent.onRestoreFinished` when the result is `NothingRestored`, as it does for `tabs_app_lock`.

`TabsBackupAgent` hands over data only if `mayLeaveThePhone` finds that Android encrypts the backup end to end or copies it straight to a new phone. Android reports this from Android 9 on, so on Android 8 the agent hands over nothing. Don't loosen this check or remove `disableIfNoEncryptionCapabilities` from `<cloud-backup>`.

## Strings

Put screen text in Compose resources under `sharedUI/composeResources/values/`, split by screen (for example, `strings_home.xml`). Access it through `dev.marzahn.tabs.ui.resources.Res`. Use format placeholders so translators can change word order. Keep the launcher label and the text of notifications in `androidApp/res/values/`.

Don't use `plurals`. It picks the text by the phone's language, but the app's text is English only. On a phone set to Japanese, which has no singular form, it would show “1 medications”. It also takes only whole numbers, and an Amount can be a fraction.

If the wording depends on a count of whole things, such as medications, write two strings: `_one` for exactly 1 and `_more` for any other count.

- **On a screen:** Write the count as `%1$d`, as in `dose_answer_remaining_one` and `dose_answer_remaining_more`. Show the text with `countStringResource` from `ui/common/CountFormatting.kt`.
- **In a notification:** Choose the string with `englishTextForCount`, from the same file, as `AndroidReminderStrings` does for `reminder_medications_due_one` and `reminder_medications_due_more`.

Pass every count in a notification as text, even if its wording never changes, as in `reminder_more_doses`: write `%1$s` in the string and give `getString` the `count.toString()`. With `%1$d`, Android would write the number in the digits of the phone's language.

`AmountFormatting.kt` in `sharedLogic` writes every quantity with its unit, for the screens and for Reminders. Its `unitWord` is the one rule for a unit's word. It knows the singular and plural of the units in `KNOWN_UNITS_BY_WORD`, and leaves any other unit as the user typed it, such as “2 scoop”. To add a unit with a plural, add it to that list. Don't put a unit's word in a string or add an “s” to it yourself. Call one of these and pass the result to the string's placeholder:

- `formatAmountWithUnit` for an Amount, such as “2½ tablets”.
- `formatStockQuantity` for a quantity of Stock.
- `formatStockNumber` for a quantity of Stock in a sentence that already gives its unit, such as the 28 in “28 of the 30 tablets”.
- `formatUnitWithoutNumber` for a unit on its own, such as “tablets”.

If the rest of the wording depends on an Amount, write two strings, like `intake_remove_body_one` and `intake_remove_body_more`. The `_one` string is for an Amount up to 1 and for any Amount in a measure such as ml. The `_more` string is for every other Amount. Use the `_more` string if `takesPluralVerb` in `AmountFormatting.kt` returns true.

## Reminders and alarms

Use `AlarmManager.setAlarmClock()` with `SCHEDULE_EXACT_ALARM` for Reminders that must fire at the set minute, including in Doze. Don't declare `USE_EXACT_ALARM` or ask for a battery-optimisation exemption.

- On first run, request `POST_NOTIFICATIONS` on Android 13+ and “Alarms & reminders” access where required. If the user denies exact alarms, explain the delay and use inexact alarms.
- Reschedule after a reboot, an app update, a time or time-zone change, or a grant of exact-alarm access. `ReminderSystemReceiver` gets the broadcasts for these.
- Test on the emulator by advancing the clock and checking that Reminders fire in Doze.

### Reminders after a gap

An alarm can fail to reach Tabs while the phone is off, Tabs is force-stopped or an update is being installed. To catch up afterwards, `ReminderStateStore` keeps the time of the next alarm and the time zone it was set in. If that time has passed, the alarm is late or never came. What happens then depends on what runs first:

| What runs | Call on `ReminderCoordinator` | If the stored time has passed |
| --- | --- | --- |
| Every start of Tabs, once storage is open, or a time or time-zone change | `rescheduleUnlessAlarmPassed` | Leaves everything as it is. The late alarm may be what started Tabs, and Android fires the alarms that a clock set forward has passed. |
| The first activity since Tabs started, `LOCKED_BOOT_COMPLETED`, `BOOT_COMPLETED` or `MY_PACKAGE_REPLACED` | `reschedule` | Fires each missed Reminder that still has Doses due. A repeat or a snoozed Reminder whose time has passed fires too. |
| The late alarm | `onAlarmFired` | Fires the same Reminders as the first activity. |
| An edit, a saved answer to a Reminder (**Take**, **Skip**, **Take all** or **Skip all**), a grant of exact-alarm access or the end of a device backup | `reschedule` or `onAlarmsHeldBack`. `onAction` saves the answer, and the save calls `reschedule`. | Does the same as the first activity, so it shows the late alarm's Reminder in its place. |
| **Snooze** or a swipe | `onAction`, `snooze` for a snooze from a screen, or `onDismissedWithoutRestoreId` for a swipe of a Reminder posted before the first unlock | Puts that Reminder away, then fires the same Reminders as an edit. |

Before the [first unlock](GLOSSARY.md#locks), [`RemindersBeforeUnlock`](#reminders-before-the-first-unlock) handles alarms, system events and swipes instead.

Every Reminder that fires [repeats](README.md#getting-started). `ReminderPhase.Repeating` holds the time of the next repeat, and `REPEAT_INTERVAL` in `ReminderCoordinator` sets the interval. `SNOOZE_LENGTH` in `ReminderSnooze.kt` in `sharedLogic` sets how long a snooze lasts. To snooze from a screen, inject `InAppSnooze` and post the `SnoozeResult` it returns to `SnoozeNotices`, so that Today shows it. `InAppSnooze` first removes the unread result of the same Reminder. A screen that stays open after a failure also shows its own Reminder's unread failure, with `SnoozeNoticeEffect`, as `DoseAnswerScreen` does. If the user leaves before closing it, Today shows it. `InAppSnooze` is the only caller of `ReminderSnooze` in `sharedUI`. `SnoozeAvailability` checks whether a screen can offer Snooze.

`reschedule` brings back the Reminders that were showing and corrects them, without sound unless a repeat is due. `rescheduleUnlessAlarmPassed` does so unless the stored time has passed. Every call in the table sets the next alarm, except `rescheduleUnlessAlarmPassed` when the stored time has passed.

A swiped Reminder leaves the stored state, so the state alone can't tell it from one that never fired. `missedToFireNow` in `ReminderReconciler` compares the Doses that are still due, today's and yesterday's, with the stored time:

- **Before the stored time, on the clock of the stored zone:** the Dose counts as reminded. If the state holds no Reminder for it, for example because the user swiped it away, it gets none.
- **Any other of these Doses whose minute has passed on the phone's clock:** its Reminder was missed, unless the state holds one. This includes a Dose whose minute a time-zone change skipped, even while Tabs was running.

When you change this code:

- Store the next alarm with its zone before you set it, as `saveAndSchedule` in `ReminderAlarms` does. If setting it fails, Tabs can then still find the Reminder it missed.
- Fire what was missed before you replace the stored time, because nothing else records it. `saveAndSchedule` does this, also for the Reminder of an alarm that is still on its way. When that alarm arrives, the new stored time tells it that the Reminder has fired, even if the user has swiped it away since.

`ReminderGapTest` covers each way a gap ends, late alarms and time-zone changes. To try a gap on the emulator, run `adb shell am force-stop dev.marzahn.tabs.debug` before a Dose is due, let its minute pass and open Tabs.

### Reminders before the first unlock

After a restart, most phones with a [screen lock](GLOSSARY.md#locks) keep the storage of apps closed until the first unlock. Until then, Tabs can't open the database, the Reminder state or any other file in its ordinary storage. Reminders work from the Reminder list instead: `reminder-list.json` in the `noBackupFilesDir` of device-protected storage, which Android opens without the screen lock.

- **While storage is open,** `ReminderAlarms.saveAndSchedule` sets the next alarm and then has `ReminderListKeeper` write the list.
- **Before the first unlock,** `RemindersBeforeUnlock` reads the list, posts or removes Reminders, sets the next alarm and writes the list back. The same Reminders fire or stay away as [after a gap](#reminders-after-a-gap), but it tells a missed Reminder from a swiped one by its status in the list: `NotShownYet` or `StaysAway`.
- **After the first unlock,** `UnlockTakeover` copies what changed in the list into the Reminder state before any work that goes through `handle` in `ReminderCoordinator`, so that a Reminder shown or swiped away before the unlock doesn't fire a second time at the unlock.

Only the parts with `directBootAware` in the manifest run before the first unlock: the three Reminder receivers and `OpenOnceUnlockedActivity`. When one of them starts Tabs, `TabsApplication` runs too. In code that can run then:

- Don't touch the database, `tabs_reminders`, the choice to show names, or anything else in ordinary storage. Android throws an exception when Tabs opens preferences there. Koin creates an object with everything its constructor takes, so don't give `RemindersBeforeUnlock` or `BeforeUnlockNotifier` anything that opens ordinary storage, such as `ReminderStateStore`.
- In `TabsApplication`, put work that needs ordinary storage in `onceUnlocked`. It runs at once if storage is already open, and otherwise at the first unlock. In an activity, cancel the `UnlockWait` it returns in `onDestroy`, as `OpenOnceUnlockedActivity` does.
- In a Reminder receiver, pass `runReminderWork` a `doneBeforeUnlock` for every event that can arrive before the first unlock. Without it, the event goes to `ReminderCoordinator`, which needs ordinary storage. Give a new system event a case in `adjustTo`, which serves both `ReminderCoordinator` and `RemindersBeforeUnlock`.
- Post only the number due and the time, through `BeforeUnlockNotifier`. Don't add actions, because Tabs can't record an answer yet.
- Send a tap to `OpenOnceUnlockedActivity`, not to `MainActivity`. It shows nothing, waits for the first unlock and then opens Tabs.

Anyone who can read a locked phone's storage can read the list. Never put a name, strength, Amount or Intake in it, or in anything else you keep in device-protected storage. If you add a field, add it to [what the README says the list holds](README.md#what-can-be-read-without-your-pin).

`RemindersBeforeUnlockTest` covers the time before the first unlock and the takeover. `ReminderListTest` covers what the list holds.

To try it on an emulator, use one on which `adb shell getprop ro.crypto.type` prints `file`, such as one with Android 13. An emulator with Android 8 opens the storage without the PIN.

1. In Tabs, add a Medication with a Dose a few minutes ahead. Leave the emulator's clock alone, because a restart can set it back.
2. Set a PIN with `adb shell locksettings set-pin 1234`.
3. Run `adb reboot` and don't unlock the emulator. `adb shell dumpsys user` shows `RUNNING_LOCKED` until you enter the PIN.
4. Look for `dev.marzahn.tabs.debug` in the output of `adb shell dumpsys alarm`. Tabs has set the alarm for the Dose.
5. Wait for the Dose's minute. The Reminder appears on the lock screen without names or actions.
6. To read the list, run `adb shell su 0 cat /data/user_de/0/dev.marzahn.tabs.debug/no_backup/reminder-list.json`. This needs a system image without Google Play.
7. Enter the PIN. The Reminder gets its actions, and its names if **Names in reminders** is on, without another sound.
8. Remove the PIN with `adb shell locksettings clear --old 1234`.

### Reminders and restoring a backup

`BackupFiles.restore` and `DeviceBackup.restoreFrom` replace all records through `ReminderCoordinator.resetAfter`, which then clears every notification and the stored Reminder state and sets the Reminders for the restored data. A `RestoreMark` stored with the Reminder state holds the restore's number and the reset step still to do. If Tabs stops during a restore, the next start, alarm or Reminder action does what is left.

After a backup file's restore, Tabs reminds of each Dose whose minute has passed and that is still due, today's or yesterday's, even if the user swiped its Reminder away before the restore. After a device backup's restore, it never reminds of Doses that passed before the Reminders were set, because the user may have taken them on the old phone. The mark's `remindersFrom` holds that time.

When you change the Reminder code:

- Run each new entry point of `ReminderCoordinator` through `handle`. Before your work runs, it waits while a restore replaces the data, takes over what changed [before the first unlock](#reminders-before-the-first-unlock) and finishes a cut-off reset. Keep the `rescheduleUnlessAlarmPassed()` call in `TabsApplication`, which finishes the reset at every start, once storage is open.
- Send each new notification action through `handleTapOn` with the `ShownReminder` it belongs to. Every action carries the number of the last restore when its Reminder was shown. If that number differs from the mark's, the action must record nothing, because the Doses it answers may be from replaced data. The one exception is a swipe of a Reminder posted before the first unlock. That Reminder has no restore number, because the mark can't be read then, so the swipe goes through `onDismissedWithoutRestoreId`. It only puts the Reminder away and records nothing.
- To record an Intake from a Reminder, hold `answering` until the Intake is saved, as `answerAll` does. A restore waits for that lock, so the answer can't end up in the restored data. Save after `handleTapOn` returns: saving reschedules, which needs the lock that `handle` holds.
- When you look for missed Reminders, start no earlier than the mark's `remindersFrom`. In `ReminderAlarms`, use `remindedUntil` instead of `readNextAlarm`: it returns the stored time of the next alarm, or `remindersFrom` if that is later.
- In code that runs while storage is open, set the Reminders' alarm only in `ReminderAlarms.saveAndSchedule`, which also [stores the next one](#reminders-after-a-gap). Before the first unlock, set it only in `RemindersBeforeUnlock.advance`, because `saveAndSchedule` needs the database and the Reminder state. Android drops an alarm that comes due while it backs Tabs up. `onAlarmsHeldBack` uses the stored time to show those Reminders when the backup ends.
- End the reset only in `saveAndSchedule`, after the next alarm is set. Let a failure to set it leave `handle`, so that the step stays for the next try and `RemindersAfterRestore` reports that the Reminders aren't set.
- Save the mark with `saveDurably` before the data is replaced and after old Reminders are cleared. It returns once the mark and the Reminder state are on disk. `writeMark`, `writeAll` and `writeNextAlarm` don't wait for the disk, so a stop can lose what they wrote unless you call `flush` after them.
- If a restore fails, put the earlier mark back and keep the Reminder state, so that snoozed Reminders and held alarms and actions still work.

`ReminderRestoreTest` covers held alarms and actions, and failed and cut-off restores. `RestoreInstrumentedTest` checks the notifications, the next alarm and a real **Take** action on a device.

## Low stock notification

`LowStockNotification` in `sharedLogic` decides when the [low stock notification](README.md#low-stock-notification) shows and with which number. `androidApp`'s `lowstock` package sets its alarm, posts it and stores its state.

`LowStockNotification.update()` sets the alarm for the next 10:00 on the phone's clock. If today's check is due, it runs it. Otherwise it only corrects the number of a notification that is still in the shade. Once storage is open, you can call it at any time and as often as you like. These call it:

- Every start of Tabs.
- The alarm, through `LowStockReceiver`.
- `runReminderWork`, after a Reminder's alarm, action or swipe and after each system event that `ReminderSystemReceiver` gets.
- `TabsBackupAgent`, when a device backup ends, because Android drops an alarm that comes due during it.
- `keepUpToDate`, on every change of Low Stock while the notification shows and Tabs runs.

A notification that should show but isn't in the shade was swiped away or removed by Android. A swipe can start Tabs, and `update()` then runs before `LowStockReceiver` gets the swipe, so `update()` never posts a missing notification again. `updateAndShowIfMissing()` does the same as `update()` and also posts it again. Call it only where Android may have removed the notification or kept it from showing:

- After a reboot or an app update, through `LowStockReceiver`.
- When the user turns notifications on or off in the phone's settings, for Tabs or for one of its channels, also through `LowStockReceiver`. Android 8 doesn't report this.
- When the user allows notifications in Android's permission dialog, through `MainActivity`, because Android 13 doesn't report that to the receiver.
- At the first activity since Tabs started, because Tabs can have been force-stopped before.

`LowStockNotice` is the state: when the last check ran, the ids of the Medications it found low, the number of the restore it belongs to and, while the notification shows, its number and when it last notified another Medication. `FileLowStockNoticeStore` keeps it in `noBackupFilesDir`.

The notification stays apart from the Reminders:

- **Its alarm:** `AndroidLowStockAlarm` uses `setWindow` with an intent of its own, so it never replaces the Reminders' alarm or shows as the phone's next alarm. Android can run it up to 10 minutes late, or later in Doze. Don't use `setAlarmClock` or an exact alarm for it.
- **Its notification:** It has its own channel, without sound or vibration, and its own group, so that Android doesn't bundle it with Reminders.
- **Before the first unlock:** Don't make `LowStockReceiver` `directBootAware`. The check needs the database.

When you change this code:

- Change the state only with `LowStockNotices.change`. It waits for a running restore and first clears the notifications that a [cut-off restore](#reminders-and-restoring-a-backup) left. State from before the last restore counts as empty, except for the time of the last check. After a failed restore, the earlier state counts again.
- Post or cancel the notification in `onceStored`, so that a stop in between can't notify twice.
- Give the notification the `notifiedAt` it was posted for. A swipe carries it back, so that the swipe of an earlier notification doesn't end a newer one.
- Never put anything but the number of Medications in the notification. It is the same on the lock screen.

A tap calls `TabsNavigator.showTopOfToday`, which closes every screen over Today and Today's dose sheet, without asking about unsaved changes. Only a form that is saving, or `DoseAnswerScreen` while it saves answers, holds it back: Today opens once the save has ended, or not at all if it failed. Call `HoldTodayBackWhile` in each form that saves in its ViewModel, and keep `isSaving` true after a successful save until the form has closed. `DoseAnswerScreen` stays open after a save, so `LeavingOnceSaved` opens Today itself once every answer is saved. An answer tapped on a `DoseAnswerScreen` behind the one in front doesn't hold Today back. A snooze doesn't hold Today back, because it runs to its end without the screen and Today says its result. The screen that would show the form's message is skipped then, so `moveToToday` in `EditMedicationNoticeHolder` gives its message to Today. The one in `StockNoticeHolder` does so only if nothing was saved, and drops the message that a save worked.

`DoseAnswerSession` posts each answer that couldn't be saved to `FailedAnswers`, and `FailedAnswerSnackbarEffect` shows it on the screen of its Reminder or, if that screen is closed or covered, on Today. Whichever shows it for half a second marks it as said. `FailedAnswers` drops an unsaid one when a restored backup has replaced the data, or when each of its Doses has a newer answer and the screen of its Reminder is closed or covered.

`LowStockNotificationTest` covers the checks and the number, `LowStockNotificationSwipeTest` the swipes, `ReminderRestoreTest` the wait for a restore, `TodayOpenedDuringASaveTest` a tap while a form is saving, `TodayOpenedWhileAnsweringAReminderTest` a tap while answers are being saved, and `FailedAnswerOfAClosedScreenTest` an answer that couldn't be saved once its screen has closed.

## Privacy and logging

- Never log a Medication name, strength, Amount, Schedule, Intake or other user-entered medication detail. This includes exceptions, crash reports and test output.
- Never put a Medication name, strength or Amount in a Reminder unless the user turned on **Names in reminders** in Settings (`ReminderNames.areShown`). Keep it off by default.
- Give a Reminder with names `VISIBILITY_PRIVATE` and a public version without them, as `AndroidReminderNotifier` does. A phone set to hide sensitive notifications then shows the public version on its lock screen, even if Tabs has stopped.
- Keep the names choice, which `FileReminderNames` stores, out of backup files and Android's [device backup](#device-backup), so that names start off on a new phone.
- Keep networking libraries and the `INTERNET` permission out of the app. Apart from what a notification shows, let records leave the phone only in backup files the user saves and in Android's [device backup](#device-backup).

### App lock

While the [app lock](GLOSSARY.md#locks) has locked Tabs, its screen may show nothing the user entered, not even for a moment.

- Show every screen, dialog, sheet and menu from inside the content of `BehindAppLock` in `App.kt`. While Tabs is locked, that content isn't composed, so an open dialog goes away with its screen. Anything you show from outside it stays in front of the lock.
- Keep whether a dialog is open, and what the user typed in it, in a ViewModel or with `retain`, so that both are back after unlocking. `remember` loses them when Tabs locks. `rememberSaveable` also brings them back after Android stopped Tabs, when an amount typed for one Dose could show up on another.
- Keep `FLAG_SECURE` set on the activity's window for as long as the app lock is on, locked or not. `MainActivity` does this with `hideFromRecentAppsAndScreenshotsWhile`. The flag keeps Tabs out of screenshots and empties its card in the recent-apps view. From Android 12 on, that view can show Tabs running in the card, which the flag doesn't empty. The cover hides the contents there.
- The cover, `coverContentsWhile`, makes the contents of every window of Tabs invisible from Android 12 on, while something else is in front of an unlocked Tabs with the app lock on, but [not in split screen](README.md#app-lock). It finds the windows itself, so a new screen, dialog, sheet or menu needs nothing for it. It also puts a `PlainWindow` in front of the windows open at that moment. A window that opens later is in front of the `PlainWindow`, and the cover hides it only by making its contents invisible. Without the `PlainWindow`, Android 13 can leave the copy menu or a text field's handles on Tabs's card in the recent-apps view, because it keeps showing a window that closes while the view opens.
- Give a new activity everything `MainActivity` has for the app lock, unless it shows nothing, like `OpenOnceUnlockedActivity`:
  - The `hideFromRecentAppsAndScreenshotsWhile` call.
  - The `ScreenWatch` observer, which locks Tabs.
  - `SystemOwnerPrompt.bindTo`, without which Tabs can't ask for a fingerprint or face on that activity.
  - For the cover, the minute while something else is in front, and the prompt that opens by itself, from Android 12 on: `FrontWatch.bindTo`, the `coverContentsWhile` call, and an `onTopResumedActivityChanged` that passes its value to `FrontWatch.topResumedChanged`.
  - A theme with `@color/surface` as its `windowBackground`, as `Theme.Tabs` has. It shows on a covered screen until the `PlainWindow` is drawn, and again when that has gone but the contents are still invisible, as while Tabs locks.
  - `BehindAppLock` around its content.
- Set `FLAG_ACTIVITY_SINGLE_TOP` on an intent that opens Tabs, as `openTabsIntent` does. Without it, the intent starts a new `MainActivity` even when Tabs is in front, and the cover can show for a moment.
- A dialog, sheet or menu has its own window, which takes the flag from the activity when it opens. Don't override that with another `SecureFlagPolicy`. One that is already open when the app lock turns on or off keeps what it had until it closes.
- Let Reminders fire and their actions work while Tabs is locked. A tap that opens Tabs goes through the lock.
- Accept the phone's screen lock wherever Tabs asks, except when the user turns the app lock on. That way a broken sensor can't shut anyone out.

The app lock uses two Android permissions, `USE_BIOMETRIC` and, for Android 8, `USE_FINGERPRINT`. Android grants both without asking the user. They come from the manifest of `androidx.biometric`, so `androidApp`'s own manifest doesn't list them.

To try the app lock on an emulator with a fingerprint sensor:

1. Set a PIN with `adb shell locksettings set-pin 1234`.
2. In the emulator's settings, open the fingerprint page under security and start adding a fingerprint. When Android asks for the sensor, run `adb emu finger touch 1` and `adb emu finger remove` in turn until the fingerprint is added.
3. In Tabs, turn on **App lock** in Settings and touch the sensor again with `adb emu finger touch 1`, then `adb emu finger remove`.
4. Leave Tabs for a minute and come back, or stop it with `adb shell am force-stop dev.marzahn.tabs.debug` and open it again. Tabs asks for the fingerprint.
5. To see the cover, use an emulator with Android 12 or later. Unlock Tabs, then open the recent-apps view straight from it: the card shows no contents. Come back within a minute, and Tabs shows the screen you left.
6. On the same emulator, pull down the notification shade over Tabs for a minute and close it. Tabs asks for the fingerprint. Cancel the prompt, then open the shade for a few seconds and close it: the prompt opens again by itself.
7. To try a finger that Android doesn't know, run `adb emu finger touch 2` and `adb emu finger remove` in turn, five times. Android then asks for the PIN.
8. To see the app lock turn itself off, remove the PIN with `adb shell locksettings clear --old 1234`, then stop Tabs and open it again.

Turn the app lock off before you take screenshots. In a device test, load `FakeOwnerPrompt` into Koin as the `OwnerPrompt` before Tabs opens, as `AppLockSettingInstrumentedTest` does, to answer without a finger.

## Build and checks

Use the `conventions` catalog for shared dependencies and `gradle/libs.versions.toml` for Tabs-specific entries. Keep the `dev-marzahn/conventions` version in sync across `settings.gradle.kts`, `build-logic/settings.gradle.kts`, `project.yaml`, `gradle/libs.versions.toml` (`conventions-testing`), the workflows in `.github/workflows/` and the links in this file. Renovate extends `github>dev-marzahn/conventions` and updates all of them but the links.

Gradle [verifies the signature](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/catalog.md#verifying-signatures) of each conventions artifact, and the Kotlin Toolchain those of the catalog and the shared plugins. Gradle reads the key from `gradle/verification-keyring.keys`, the Kotlin Toolchain from `trusted-keys/com.github.dev-marzahn.conventions.asc`. The two files are the same, so change both.

`conventions.android-app` and `conventions.kmp-library` apply the shared detekt, test-tier and Android Lint conventions. `tabs.checks` adds Compose rules, `config/lint.xml` and the merged manifest checks. It also takes detekt on unit tests and on the JVM build of the shared modules out of `fastCheck`, and registers `detektNightly`, which runs them.

With both build tools, a unit test run fails if JUnit would skip a test with only a warning, such as a test that returns a value. Write `= runBlocking<Unit> {` if the last line of the block returns something. The setting is `junit.platform.discovery.issue.severity.critical`. For Gradle it is in `tabs.checks` and `build-logic/build.gradle.kts`, and for the Kotlin Toolchain in `common.module-template.yaml` and the `module.yaml` of each plugin.

Run this on your change while you work:

```sh
./kotlin do affected-check
```

It compiles every module, the unit tests and the [walk](#the-walk-through-the-shrunk-app), and runs the [fast tests your change can reach](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/quality.md#which-tests-it-runs). After a change to a [build file](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/toolchain/test-tiers.md#the-affected-check), it runs every fast test. The conventions' docs list [changes whose tests it can miss](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/quality.md#what-it-cant-see).

Run the pull request's check before you push:

```sh
./kotlin do fast-check
```

It compiles the same, and runs every fast test, detekt, the copy-paste check and the check for the `INTERNET` permission.

A pull request runs nothing with Gradle, but [canaries, nightlies and releases](#ci-and-publication) do. If you changed a Gradle file, `build-logic` or a device test, run this too:

```sh
./gradlew affectedCheck
```

It compiles the debug build and the tests, device tests included. It runs detekt on the Kotlin files you changed, the `build-logic` checks and the fast tests your change can reach.

These run only after the merge, in [CI](#ci-and-publication):

- **Before a canary or nightly:** the [release build with its Lint](#release-apks) and the [walk through the shrunk app](#the-walk-through-the-shrunk-app).
- **In the nightly:** the `build-logic` checks, heavy tests, device tests, `lint` and `detektNightly`, which includes detekt on the device tests.

With Gradle, these run more than `affectedCheck` does:

| From the repository root | What runs |
| --- | --- |
| `./gradlew fastCheck` | Compilation, typed detekt on common and Android main code (including Android API checks), all unit tests not marked heavy, `build-logic` checks, the copy-paste check and `verifyNoInternetPermission*` on app and library manifests. It runs `androidApp`'s unit tests on the debug build only. |
| `./gradlew check` | The same checks, plus typed detekt on unit tests and on the JVM build of the shared modules, and `androidApp`'s unit tests on the release build. CI doesn't run those release tests unless they are marked heavy. |
| `./gradlew detektNonDebug` | Typed detekt on what `check` leaves out: device tests, release and smoke code, and `smoke-test`. |
| `./gradlew detektNightly` | All typed detekt that `fastCheck` leaves out: `detektNonDebug`, and detekt on unit tests and on the JVM build of the shared modules. |
| `./gradlew heavyTest` | The unit tests [marked heavy](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/quality.md#marking-a-test-heavy). |
| `./gradlew lint` | Android Lint. A warning or an error fails the build. |
| `./gradlew :androidApp:connectedDebugAndroidTest` | The device tests, on a connected device or emulator. |

With the Kotlin Toolchain, `./kotlin do heavy-tests` runs the unit tests marked heavy. `./kotlin check` runs the [other unit tests](#building-with-the-kotlin-toolchain) and every check in this table. Each also runs alone:

| From the repository root | What runs |
| --- | --- |
| `./kotlin check detekt` | Typed detekt on the main code and unit tests of `androidApp` and the shared modules, for the JVM and for Android (including Android API checks), and on `smoke-test`. |
| `./kotlin check copyPaste` | The copy-paste check. |
| `./kotlin check lint` | Android Lint on the debug build of `androidApp` and the shared modules. A warning or an error fails it. For another build, add `-v release` or `-v smoke`. |
| `./kotlin check noInternetPermission` | The check for the `INTERNET` permission. |

Both build tools read the same settings in `config/` and the same baselines. `detekt-baseline.xml` in a shared module is for its tests. Their detekt differs in two places:

- **Device tests in `androidApp/androidTest`:** only Gradle checks them.
- **`smoke-test`:** the Kotlin Toolchain takes its code for tests, so the rule `RealTimeWait` reports `Thread.sleep` there. With Gradle it doesn't.

The check for the `INTERNET` permission merges the manifests of the `debug`, `release` and `smoke` variants with those of their libraries, without building the APKs, and fails if one has the permission or is missing. If you add a variant to `androidApp/module.yaml`, add it to `variants` in `plugins/no-internet/plugin.yaml` too.

Run the device tests on an emulator or on a phone with no [screen lock](GLOSSARY.md#locks): some set the PIN 1234 and clear it again, and before each test the runner clears a PIN 1234 that is still set.

If the [copy-paste check](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/quality.md#copy-paste-check), `cpdCheck` in Gradle and `copyPaste` in the Kotlin Toolchain, flags Kotlin code in your change, extract the shared code and call it from each site. Don't clear a failure with `./gradlew cpdBaseline` or `./kotlin do writeCopyPasteBaseline`.

The check matches accepted copies in a module's `config/cpd/baseline.txt` by code hash, token count and file paths, so it also flags an accepted copy after you move it to another file or remove one of the other copies. Only then, correct the paths on its line by hand and keep them sorted. Keep the hash and the token count, and don't add a line.

To see which heavy and device tests failed or were skipped in a nightly, read its [job summary](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#failed-and-skipped-tests). A device test still running after 6 minutes fails with `TestTimeLimitException`, and the summary then names it, with the line of the test's class where it was stuck if the stack trace has one.

### The walk through the shrunk app

`FirstDoseWalk` in the `smoke-test` module opens Tabs on an emulator and goes from first run to a taken Dose. It walks the [smoke build](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/plugins.md#the-smoke-build), a copy of the release build that R8 shrinks by the same rules, signed with the debug key. See [when CI runs the walk](#published-apks).

To run it yourself, start an emulator, uninstall any `dev.marzahn.tabs` signed with another key, and run:

```sh
./gradlew :smoke-test:connectedSmokeAndroidTest
```

The walk changes the emulator's time zone and doesn't set it back.

After you change the walk, run `./kotlin do affected-check`, which compiles it. Gradle's `affectedCheck` and `fastCheck` don't, but `./gradlew :smoke-test:compileSmokeSources` does. If you change the text or content descriptions of a screen it goes through, update the walk too.

## Release APKs

To build a release APK locally, pass its version as `conventionsVersion`:

```sh
./gradlew :androidApp:assembleRelease -PconventionsVersion=100.1.0
```

The build runs [`lintRelease`](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/quality.md#android-lint) before it packages the APK. Look for the APK in `androidApp/build/outputs/apk/release/`. It is unsigned (`androidApp-release-unsigned.apk`) unless you set [the four signing variables](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/plugins.md#signing-the-release-build).

The conventions' docs list [the versions you can pass](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/plugins.md#the-apps-version), the version a build gets without the property, and [how `versionCode` follows from it](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/plugins.md#how-versioncodes-are-ordered).

## CI and publication

Pull requests merge into `main` through GitHub's merge queue, which tests each one on a commit that combines it with `main` and the pull requests ahead of it.

| Trigger | What GitHub Actions runs |
| --- | --- |
| Pull request | [`./kotlin do fast-check`](#build-and-checks) and the [size check](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#pull-request-size) |
| Merge queue | `./kotlin do fast-check` |
| Push to `main` | `./kotlin do fast-check`, and separately the canary, which Gradle builds: the signed APK and the [walk through the shrunk app](#the-walk-through-the-shrunk-app) |
| Nightly (02:15 UTC or manual run on `main`) | [Unless a scheduled run finds that the commit already passed](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#nightly-tests), all with Gradle: `fastCheck`, `heavyTest`, `lint`, `detektNightly`, and `connectedDebugAndroidTest` on API 26 and 37.0. If they pass, the signed APK and the walk, followed by random input events. |
| **Promote a nightly** (manual run on `main`) | The signed APK of [a release](#releasing) |
| Drift check (02:45 UTC or manual run) | The [conventions drift check](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/keeping-up.md#the-drift-check) |

A failed test doesn't always fail a pull request's check: some open an issue labelled `flaky-test` instead. The conventions' docs explain [how CI treats flaky tests](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#flaky-tests) and when to close such an issue.

### Releasing

A release is a nightly that testers have used, built again from the same commit with the release's version. To release one, open the repository's **Actions** tab, choose **Promote a nightly** and run it on `main` with the version and the nightly's commit. Or use the GitHub CLI:

```sh
gh workflow run promote.yml -f version=100.1.0 -f nightly=<commit>
```

The run builds and signs the APK and writes the release notes. It then waits for one review in the GitHub environment `release`. Once a reviewer approves, it tags the nightly's commit `v100.1.0` and publishes the release. No tests run again.

The conventions' docs say [how to review a release](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#the-review-before-a-release) and [what to do when one is rejected or its review expires](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#when-a-release-is-rejected-or-expires). They also say [where to find the nightly's commit and which versions you can use](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#promoting-a-nightly), and [what to do when a promotion is refused](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#when-a-promotion-is-refused).

### Published APKs

Find signed APKs on [GitHub Releases](https://github.com/dev-marzahn/tabs/releases). The rolling prerelease titles omit the commit hash.

| Trigger | Release title | Asset |
| --- | --- | --- |
| Push to `main` | `Canary X.Y.Z+N` | `tabs-canary.apk` |
| Nightly | `Nightly X.Y.Z+N` | `tabs-nightly.apk` |
| [Promoted nightly](#releasing), tagged `vX.Y.Z` | `X.Y.Z` | `tabs-X.Y.Z.apk` |

Each release also has [`SHA256SUMS`](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#checksums-and-file-names), the APK's checksum. Only a promoted nightly's files have an attestation, which [the README says how to check](README.md#checking-a-release).

CI publishes a canary or nightly only after the `smoke-test` module opened the shrunk app on an emulator and [walked through it](#the-walk-through-the-shrunk-app). If the walk fails, or Tabs crashes or stops responding, CI publishes nothing. The conventions' docs say [how to read the failure](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#when-the-smoke-job-fails).

Not every push to `main` gets its own canary, and a green run can publish nothing. The conventions' docs explain [both](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#canary-and-nightly). If GitHub finds no runner for a job of a canary, nightly or [release](#releasing), `retry.yml` [runs it again](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#when-github-has-no-runner).

### Secrets

The conventions' [four signing secrets](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#signing) and `TRUD_API_KEY` are in the GitHub environment `signing`. Canaries, nightlies and promoted releases are built and signed there. The environment `release` only holds back publishing a release until [the review](#releasing). Both environments deploy only from `main`. The conventions' docs say [what each build does if a secret is missing](https://github.com/dev-marzahn/conventions/blob/111.0.0/docs/workflows.md#the-apks-secrets).

The build uses `TRUD_API_KEY` to download dm+d for the [Catalogue](#catalogue). Without it:

- A release fails before the build.
- A canary or nightly is published with the made-up Catalogue, and its run shows a warning.

With the key, a [failed dm+d fetch](#failed-dmd-fetches) fails the build of all three, and that run publishes nothing.
