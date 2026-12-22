package dev.marzahn.tabs.logic.di

import dev.marzahn.tabs.logic.backup.backupModule
import dev.marzahn.tabs.logic.catalogue.Catalogue
import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationEditor
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.StockRepository
import kotlinx.datetime.TimeZone
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import kotlin.time.Clock

val logicModule = module {
  includes(backupModule)
  single { Catalogue() }
  single<Clock> { Clock.System }
  single<TimeZoneProvider> { TimeZoneProvider(TimeZone::currentSystemDefault) }
  single<TabsDatabase> { buildTabsDatabase(get()) }
  single<TransactionRunner> { RoomTransactionRunner(get()) }
  single { get<TabsDatabase>().medicationDao() }
  single { get<TabsDatabase>().scheduleDao() }
  single { get<TabsDatabase>().intakeDao() }
  single { get<TabsDatabase>().stockDao() }
  single { ScheduleVersioning(get()) }
  single { ScheduleRepository(get(), get(), get(), get(), get(), get(), get()) }
  singleOf(::MedicationRepository)
  singleOf(::MedicationEditor)
  single { IntakeRepository(get(), get(), get(), get(), get()) }
  single { UnscheduledIntakeRepository(get(), get(), get(), get(), get()) }
  singleOf(::StockRepository)
  single { Doses(get(), get(), get(), get(), get()) }
  single { History(get(), get(), get(), get(), get(), get()) }
}
