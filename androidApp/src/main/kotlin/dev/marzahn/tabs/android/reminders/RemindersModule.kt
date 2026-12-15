package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.reminders.ActiveReminders
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import org.koin.dsl.module

val remindersModule = module {
  single<ReminderStateStore> { SharedPreferencesReminderStateStore(get()) }
  single<ActiveReminders> { get<ReminderStateStore>() }
  single<ReminderAlarmGateway> { AndroidAlarmGateway(get()) }
  single<ReminderTimeFormatter> { AndroidReminderTimeFormatter(get()) }
  single<ReminderStrings> { AndroidReminderStrings(get()) }
  single { ReminderTextFormatter(get(), get()) }
  single<ReminderNotifier> { AndroidReminderNotifier(get(), get()) }
  single {
    ReminderCoordinator(
      doses = lazy { get<Doses>() },
      intakeRepository = lazy { get<IntakeRepository>() },
      clock = get(),
      timeZoneProvider = get(),
      stateStore = get(),
      alarmGateway = get(),
      notifier = get(),
    )
  }
  single<ReminderScheduler> { get<ReminderCoordinator>() }
}
