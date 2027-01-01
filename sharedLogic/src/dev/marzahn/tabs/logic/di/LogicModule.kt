package dev.marzahn.tabs.logic.di

import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.backup.RemindersAfterRestore
import dev.marzahn.tabs.logic.backup.backupModule
import dev.marzahn.tabs.logic.catalogue.Catalogue
import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.MinuteTicks
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.minuteTickerFlow
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationEditor
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.stock.StockRepository
import kotlinx.datetime.TimeZone
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.time.Clock

val answersFromReminders = named("answersFromReminders")

val logicModule = module {
  includes(backupModule)
  single { Catalogue() }
  single<Clock> { Clock.System }
  single<TimeZoneProvider> { TimeZoneProvider(TimeZone::currentSystemDefault) }
  single<TabsDatabase> { buildTabsDatabase(get()) }
  single { RoomTransactionRunner(get()) }
  single { ScreenWrites(get<RoomTransactionRunner>(), get<ReminderReset>().lastRestoreId) } bind
    TransactionRunner::class
  single { get<TabsDatabase>().medicationDao() }
  single { get<TabsDatabase>().scheduleDao() }
  single { get<TabsDatabase>().intakeDao() }
  single { get<TabsDatabase>().stockDao() }
  singleOf(::ScheduleVersioning)
  singleOf(::ScheduleRepository)
  singleOf(::MedicationRepository)
  singleOf(::MedicationEditor)
  singleOf(::IntakeRepository)
  single(answersFromReminders) {
    IntakeRepository(get<RoomTransactionRunner>(), get(), get(), get(), clock = get(), timeZoneProvider = get())
  }
  singleOf(::UnscheduledIntakeRepository)
  singleOf(::StockRepository)
  singleOf(::Doses)
  single<MinuteTicks> {
    val clock = get<Clock>()
    MinuteTicks { minuteTickerFlow(clock) }
  }
  single { LowStocks(get(), get(), get<RoomTransactionRunner>(), get(), get()) }
  singleOf(::History)
  singleOf(::RemindersAfterRestore)
}
