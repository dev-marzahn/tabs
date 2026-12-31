package dev.marzahn.tabs.logic.di

import androidx.room.Room
import androidx.room.RoomDatabase
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupStaging
import dev.marzahn.tabs.logic.backup.FakeReminderReset
import dev.marzahn.tabs.logic.backup.FileRestoreFailures
import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.backup.RemindersAfterRestore
import dev.marzahn.tabs.logic.database.ReplacedDataException
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.test.FakeReminderScheduler
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class LogicModuleTest {
  @Test
  fun logicModuleResolvesDatabaseRepositoriesAndDoses() = withLogicModule {
    assertNotNull(get<TabsDatabase>())
    assertNotNull(get<MedicationRepository>())
    assertNotNull(get<ScheduleRepository>())
    assertNotNull(get<IntakeRepository>())
    assertNotNull(get<UnscheduledIntakeRepository>())
    assertNotNull(get<Doses>())
    assertNotNull(get<History>())
    assertNotNull(get<LowStocks>())
    assertNotNull(get<BackupFiles>())
    assertNotNull(get<RemindersAfterRestore>())
  }

  @Test
  fun onlyAnswersFromRemindersAreStoredWhileScreensStillShowReplacedData() = withLogicModule {
    val dose = DoseRef(scheduleId = 1, scheduledAt = LocalDateTime(2026, 12, 14, 9, 0))
    get<ScreenWrites>().onDataReplaced(restoreId = 1)

    assertFailsWith<ReplacedDataException> { get<IntakeRepository>().clearForDose(dose) }
    get<IntakeRepository>(answersFromReminders).clearForDose(dose)
  }

  private fun withLogicModule(block: suspend Koin.() -> Unit) = runBlocking {
    val app = koinApplication {
      modules(
        logicModule,
        module {
          single<RoomDatabase.Builder<TabsDatabase>> { Room.inMemoryDatabaseBuilder<TabsDatabase>() }
          single<ReminderScheduler> { FakeReminderScheduler() }
          single<ReminderReset> { FakeReminderReset() }
          single { BackupStaging(File("unused")) { path -> Room.databaseBuilder<TabsDatabase>(path) } }
          single { FileRestoreFailures(File("unused")) }
        },
      )
    }
    try {
      app.koin.block()
    } finally {
      app.koin.get<TabsDatabase>().close()
      app.close()
    }
  }
}
