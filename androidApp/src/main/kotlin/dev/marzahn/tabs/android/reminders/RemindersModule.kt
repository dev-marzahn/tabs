package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.backup.RestoreGate
import dev.marzahn.tabs.logic.di.answersFromReminders
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.reminders.ActiveReminders
import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.ReminderSnooze
import dev.marzahn.tabs.logic.reminders.ShownReminders
import dev.marzahn.tabs.logic.repository.IntakeRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val remindersModule = module {
  single<ReminderStateStore> { SharedPreferencesReminderStateStore(get()) }
  single<ActiveReminders> { get<ReminderStateStore>() }
  single<ReminderList> { FileReminderList(androidContext().createDeviceProtectedStorageContext().noBackupFilesDir) }
  single<ReminderAlarmGateway> { AndroidAlarmGateway(get()) }
  single<ReminderStrings> { AndroidReminderStrings(get()) }
  single { ReminderTextFormatter(get()) }
  single<ReminderNames> { FileReminderNames(androidContext().noBackupFilesDir, lazy { get<ShownReminders>() }) }
  single<ReminderNotifier> {
    val stateStore = get<ReminderStateStore>()
    val names = get<ReminderNames>()
    AndroidReminderNotifier(
      get(),
      get(),
      restoreId = { stateStore.readMark().restoreId },
      areNamesShown = { names.areShown.value },
    )
  }
  single<BeforeUnlockNotifier> { AndroidBeforeUnlockNotifier(get(), get()) }
  single<FirstUnlock> { AndroidFirstUnlock(get()) }
  single { RemindersBeforeUnlock(get(), get(), get(), get(), get(), get()) }
  single<ChangesBeforeUnlock> { get<RemindersBeforeUnlock>() }
  single {
    ReminderCoordinator(
      doses = lazy { get<Doses>() },
      intakeRepository = lazy { get<IntakeRepository>(answersFromReminders) },
      clock = get(),
      timeZoneProvider = get(),
      stateStore = get(),
      alarmGateway = get(),
      notifier = get(),
      reminderList = get(),
      changesBeforeUnlock = get(),
    )
  }
  single<ReminderScheduler> { get<ReminderCoordinator>() }
  single<ReminderReset> { get<ReminderCoordinator>() }
  single<ReminderSnooze> { get<ReminderCoordinator>() }
  single<RestoreGate> { get<ReminderCoordinator>().restoreGate }
  single<ShownReminders> { get<ReminderCoordinator>().shownReminders }
}
