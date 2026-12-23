package dev.marzahn.tabs.ui.settings

import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.ui.backup.BackupFileName
import dev.marzahn.tabs.ui.backup.BackupFilePicker
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val reminderNames = InMemoryReminderNames()
  private val scheduleDao = InMemoryScheduleDao()
  private val medicationDao = InMemoryMedicationDao(scheduleDao)
  private val medicationRepository = MedicationRepository(
    medicationDao = medicationDao,
    stockDao = InMemoryStockDao(),
    scheduleVersioning = ScheduleVersioning(scheduleDao),
    intakeDao = InMemoryIntakeDao(),
    transactionRunner = InMemoryTransactionRunner(medicationDao, scheduleDao),
    reminderScheduler = FakeReminderScheduler(),
    clock = FakeClock(Instant.parse("2026-12-14T09:00:00Z")),
  )

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aChoiceThatCannotBeSavedStaysAsItWasAndIsToldUntilASaveWorks() = runTest(dispatcher) {
    val viewModel = createViewModel()

    reminderNames.canSave = false
    viewModel.showNames(true)
    runCurrent()
    assertFalse(viewModel.namesAreShown.value)
    assertNotNull(viewModel.untoldSaveFailure.value)

    reminderNames.canSave = true
    viewModel.showNames(true)
    runCurrent()
    assertTrue(viewModel.namesAreShown.value)
    assertNull(viewModel.untoldSaveFailure.value)
  }

  @Test
  fun acknowledgingAFailureLeavesALaterOneUntold() = runTest(dispatcher) {
    val viewModel = createViewModel()
    reminderNames.canSave = false
    viewModel.showNames(true)
    runCurrent()
    val first = assertNotNull(viewModel.untoldSaveFailure.value)
    viewModel.showNames(true)
    runCurrent()

    viewModel.acknowledge(first)

    val second = assertNotNull(viewModel.untoldSaveFailure.value)
    viewModel.acknowledge(second)
    assertNull(viewModel.untoldSaveFailure.value)
  }

  @Test
  fun namesCanBeTurnedOnWhileTheMedicationsCannotBeRead() = runTest(dispatcher) {
    medicationDao.failObserve = true
    val viewModel = createViewModel()
    runCurrent()
    assertIs<BackupSectionState.Error>(viewModel.backupSection.value)

    viewModel.showNames(true)
    runCurrent()

    assertTrue(viewModel.namesAreShown.value)
  }

  private fun createViewModel() =
    SettingsViewModel(medicationRepository, reminderNames, RestoreFileChooser(UnusedFilePicker, TabsNavigator()))
}

private object UnusedFilePicker : BackupFilePicker {
  override suspend fun chooseWhereToSave(suggestedName: BackupFileName) = error("Not saved here")

  override suspend fun chooseFileToOpen() = error("Not opened here")
}

private class InMemoryReminderNames : ReminderNames {
  override val areShown = MutableStateFlow(false)
  var canSave = true

  override suspend fun setShown(shown: Boolean): Boolean {
    if (canSave) areShown.value = shown
    return canSave
  }
}
