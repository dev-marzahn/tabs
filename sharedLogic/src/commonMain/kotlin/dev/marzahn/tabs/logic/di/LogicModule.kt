package dev.marzahn.tabs.logic.di

import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.datetime.TimeZone
import org.koin.dsl.module
import kotlin.time.Clock

val logicModule = module {
  single<Clock> { Clock.System }
  single<TimeZoneProvider> { TimeZoneProvider(TimeZone::currentSystemDefault) }
  single<TabsDatabase> { buildTabsDatabase(get()) }
  single { get<TabsDatabase>().medicationDao() }
  single { get<TabsDatabase>().scheduleDao() }
  single { get<TabsDatabase>().intakeDao() }
  single { MedicationRepository(get()) }
  single { ScheduleRepository(get(), get(), get()) }
  single { IntakeRepository(get(), get()) }
  single { Doses(get(), get(), get(), get(), get()) }
}
