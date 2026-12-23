package dev.marzahn.tabs.ui.backup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
internal class RestoreHarness {
  val picker = FakeFilePicker()
  val savedState = SavedStateHandle()
  val screen = ViewModelStore()
  val notices = FakeRestoredBackupNotices()
  val file = backupSource("first")
  private val chooser = RestoreFileChooser(picker, TabsNavigator())
  private val scheduleDao = InMemoryScheduleDao()
  val medicationDao = InMemoryMedicationDao(scheduleDao)
  val medications = MedicationRepository(
    medicationDao = medicationDao,
    stockDao = InMemoryStockDao(),
    scheduleVersioning = ScheduleVersioning(scheduleDao),
    intakeDao = InMemoryIntakeDao(),
    transactionRunner = InMemoryTransactionRunner(medicationDao, scheduleDao),
    reminderScheduler = FakeReminderScheduler(),
    clock = FakeClock(Instant.parse("2026-12-15T09:00:00Z")),
  )

  context(scope: TestScope)
  fun openPickedFile(files: FakeRestoreFiles): RestoreBackupViewModel {
    scope.launch { chooser.choose() }
    scope.runCurrent()
    picker.answerOpening(FileChoice.Chosen(file))
    scope.runCurrent()
    return createViewModel(files, chooser).also {
      screen.put("restore", it)
      scope.runCurrent()
    }
  }

  fun reopenAfterStop(files: FakeRestoreFiles) = createViewModel(files, RestoreFileChooser(picker, TabsNavigator()))

  private fun createViewModel(files: FakeRestoreFiles, chooser: RestoreFileChooser) =
    RestoreBackupViewModel(chooser, files, medications, { TimeZone.of("Europe/Berlin") }, notices, savedState)
}

internal val RestoreBackupViewModel.step get() = progress.value.step

internal val RestoreBackupViewModel.exit get() = (progress.value as? RestoreProgress.Ended)?.exit

internal data class PostedNotice(val medicationCount: Int, val remindersAreSet: Boolean)

internal class FakeRestoredBackupNotices : RestoredBackupNotices {
  val posted = mutableListOf<PostedNotice>()
  var failuresSaid = 0
    private set

  override fun post(medicationCount: Int, remindersAreSet: Boolean) {
    posted += PostedNotice(medicationCount, remindersAreSet)
  }

  override fun failureWasSaid() {
    failuresSaid++
  }
}

internal fun backupSource(content: String) = BackupSource { content.byteInputStream() }
