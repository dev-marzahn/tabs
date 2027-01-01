package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.remember
import androidx.room.Room
import dev.marzahn.tabs.logic.backup.RemindersAfterRestore
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeHolder
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNoticeHolder
import dev.marzahn.tabs.ui.backup.BackupSaver
import dev.marzahn.tabs.ui.backup.FakeBackupFiles
import dev.marzahn.tabs.ui.backup.FakeDestination
import dev.marzahn.tabs.ui.backup.FakeDestinations
import dev.marzahn.tabs.ui.backup.FakeRecords
import dev.marzahn.tabs.ui.intake.IntakeNoticeHolder
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.stock.StockNoticeHolder
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
internal class WholeToday(harness: HomeTestHarness) {
  private val database = buildTabsDatabase(Room.inMemoryDatabaseBuilder<TabsDatabase>())
  private val phone = FakePhoneReminders()

  val module = module {
    single { StockNoticeHolder() }
    single { EditMedicationNoticeHolder() }
    single { SavedMedicationNoticeHolder() }
    single { IntakeNoticeHolder() }
    single { harness.restoreFileChooser }
    single<ReminderScheduler> { harness.repositoryReminders }
    single { BackupSaver(FakeBackupFiles(), FakeRecords(), FakeDestinations(FakeDestination())) }
    single { RestoredReminders(RemindersAfterRestore(phone, database), phone, FakeRestoreFailures()) }
    navigation<Home> {
      HomeScreen(
        onAddMedication = {},
        topBarNavigation = TodayTopBarNavigation({}, {}, {}),
        listNavigation = TodayListNavigation({}, {}, {}),
        viewModel = remember { harness.createViewModel() },
      )
    }
  }

  fun close() = database.close()
}
