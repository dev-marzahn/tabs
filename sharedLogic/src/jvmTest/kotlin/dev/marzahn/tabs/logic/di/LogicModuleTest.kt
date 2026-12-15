package dev.marzahn.tabs.logic.di

import androidx.room.Room
import androidx.room.RoomDatabase
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertNotNull

class LogicModuleTest {
  @Test
  fun logicModuleResolvesDatabaseRepositoriesAndDoses() {
    val app = koinApplication {
      modules(
        logicModule,
        module {
          single<RoomDatabase.Builder<TabsDatabase>> { Room.inMemoryDatabaseBuilder<TabsDatabase>() }
          single<ReminderScheduler> { FakeReminderScheduler() }
        },
      )
    }
    try {
      assertNotNull(app.koin.get<TabsDatabase>())
      assertNotNull(app.koin.get<MedicationRepository>())
      assertNotNull(app.koin.get<ScheduleRepository>())
      assertNotNull(app.koin.get<IntakeRepository>())
      assertNotNull(app.koin.get<UnscheduledIntakeRepository>())
      assertNotNull(app.koin.get<Doses>())
      assertNotNull(app.koin.get<History>())
    } finally {
      app.koin.get<TabsDatabase>().close()
      app.close()
    }
  }
}
