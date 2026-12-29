package dev.marzahn.tabs.ui.settings

import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.lock.KeptAppLock
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.logic.lock.UnlockMeans
import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.ui.backup.BackupFileName
import dev.marzahn.tabs.ui.backup.BackupFilePicker
import dev.marzahn.tabs.ui.backup.RestoreFileChooser
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.settings_lock_off_none_set_up_body
import dev.marzahn.tabs.ui.resources.settings_lock_off_none_usable_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_no_screen_lock_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_none_set_up_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_none_usable_body
import dev.marzahn.tabs.ui.resources.settings_lock_still_off
import dev.marzahn.tabs.ui.resources.settings_lock_still_off_locked_out
import dev.marzahn.tabs.ui.resources.settings_lock_still_on
import dev.marzahn.tabs.ui.resources.settings_lock_still_on_locked_out
import dev.marzahn.tabs.ui.resources.settings_not_saved
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.jetbrains.compose.resources.StringResource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TestTimeSource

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
  private val lockStorage = InMemoryAppLockStorage()
  private val owner = AnsweringOwner()
  private val time = TestTimeSource()
  private val appLock = BiometricAppLock(lockStorage, owner, time)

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
    assertNotNull(viewModel.untoldFailure.value)

    reminderNames.canSave = true
    viewModel.showNames(true)
    runCurrent()
    assertTrue(viewModel.namesAreShown.value)
    assertNull(viewModel.untoldFailure.value)
  }

  @Test
  fun acknowledgingAFailureLeavesALaterOneUntold() = runTest(dispatcher) {
    val viewModel = createViewModel()
    reminderNames.canSave = false
    viewModel.showNames(true)
    runCurrent()
    val first = assertNotNull(viewModel.untoldFailure.value)
    viewModel.showNames(true)
    runCurrent()

    viewModel.acknowledge(first)

    val second = assertNotNull(viewModel.untoldFailure.value)
    viewModel.acknowledge(second)
    assertNull(viewModel.untoldFailure.value)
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

  @Test
  fun theLockChangesOnlyOnceTheOwnerIsConfirmedAlsoWhileTheMedicationsCannotBeRead() = runTest(dispatcher) {
    medicationDao.failObserve = true
    val viewModel = createViewModel()

    for (turnOn in listOf(true, false)) {
      viewModel.tapLock(turnOn)
      runCurrent()
      assertEquals(!turnOn, viewModel.appLockSetting.value.isOn)

      owner.answer(PromptAnswer.Confirmed)
      runCurrent()
      assertEquals(turnOn, viewModel.appLockSetting.value.isOn)
      assertNull(viewModel.untoldFailure.value)
    }
  }

  @Test
  fun aLockThatWasNotChangedStaysAsItWasAndSaysWhy() = runTest(dispatcher) {
    val viewModel = createViewModel()
    fun messageAfter(answer: PromptAnswer): StringResource? {
      val wasOn = viewModel.appLockSetting.value.isOn
      viewModel.tapLock(turnOn = !wasOn)
      runCurrent()
      owner.answer(answer)
      runCurrent()
      assertEquals(wasOn, viewModel.appLockSetting.value.isOn)
      return viewModel.untoldFailure.value?.message
    }

    assertEquals(Res.string.settings_lock_still_off, messageAfter(PromptAnswer.NotRecognised))
    assertEquals(Res.string.settings_lock_still_off, messageAfter(PromptAnswer.BiometricGone))
    assertEquals(Res.string.settings_lock_still_off_locked_out, messageAfter(PromptAnswer.LockedOut))
    assertNull(messageAfter(PromptAnswer.Cancelled))
    lockStorage.canKeep = false
    assertEquals(Res.string.settings_not_saved, messageAfter(PromptAnswer.Confirmed))

    lockStorage.canKeep = true
    viewModel.tapLock(turnOn = true)
    owner.answer(PromptAnswer.Confirmed)
    runCurrent()

    assertEquals(Res.string.settings_lock_still_on, messageAfter(PromptAnswer.NotRecognised))
    assertEquals(Res.string.settings_lock_still_on, messageAfter(PromptAnswer.BiometricGone))
    assertEquals(Res.string.settings_lock_still_on_locked_out, messageAfter(PromptAnswer.LockedOut))
    assertNull(messageAfter(PromptAnswer.Cancelled))
    lockStorage.canKeep = false
    assertEquals(Res.string.settings_not_saved, messageAfter(PromptAnswer.Confirmed))
  }

  @Test
  fun comingBackFromThePhonesPinPageWithoutAnAnswerSaysNothing() = runTest(dispatcher) {
    val viewModel = createViewModel()
    viewModel.tapLock(turnOn = true)
    owner.answer(PromptAnswer.Confirmed)
    runCurrent()

    for (timeOnThePage in listOf(59.seconds, 1.minutes)) {
      for (answer in listOf(PromptAnswer.LockedOut, PromptAnswer.BiometricGone)) {
        viewModel.tapLock(turnOn = false)
        runCurrent()
        appLock.wentOffScreen()
        time += timeOnThePage
        appLock.cameOnScreen()
        owner.answer(answer)
        runCurrent()

        assertTrue(viewModel.appLockSetting.value.isOn)
        assertNull(viewModel.untoldFailure.value, "$answer after $timeOnThePage")

        if (appLock.isLocked.value) owner.answer(PromptAnswer.Confirmed)
        appLock.unlock("Title")
      }
    }
  }

  @Test
  fun aPromptThatEndedWithTabsLockedSaysNothing() = runTest(dispatcher) {
    val viewModel = createViewModel()
    viewModel.tapLock(turnOn = true)
    owner.answer(PromptAnswer.Confirmed)
    runCurrent()

    viewModel.tapLock(turnOn = false)
    runCurrent()
    appLock.lock()
    owner.answer(PromptAnswer.LockedOut)
    runCurrent()

    assertNull(viewModel.untoldFailure.value)
  }

  @Test
  fun aBiometricRemovedBeforeTurningOnEndedChangesTheRowAndSaysNothingElse() = runTest(dispatcher) {
    for (isPromptOpen in listOf(false, true)) {
      owner.means = UnlockMeans.UsableBiometric
      appLock.cameOnScreen()
      val viewModel = createViewModel()

      if (!isPromptOpen) owner.means = UnlockMeans.NoBiometricSetUp
      viewModel.tapLock(turnOn = true)
      runCurrent()
      if (isPromptOpen) {
        owner.means = UnlockMeans.NoBiometricSetUp
        owner.answer(PromptAnswer.BiometricGone)
        runCurrent()
      }

      assertEquals(Res.string.settings_lock_off_none_set_up_body, viewModel.appLockSetting.value.line)
      assertNull(viewModel.untoldFailure.value)
    }
  }

  @Test
  fun aSensorThatStopsWhileTurningOnLeavesTheRowUsableAndSaysTheLockIsStillOff() = runTest(dispatcher) {
    val viewModel = createViewModel()
    viewModel.tapLock(turnOn = true)
    runCurrent()

    owner.means = UnlockMeans.NoUsableBiometric
    owner.answer(PromptAnswer.BiometricGone)
    runCurrent()

    assertTrue(viewModel.appLockSetting.value.canBeChanged)
    assertEquals(Res.string.settings_lock_still_off, viewModel.untoldFailure.value?.message)
  }

  @Test
  fun theLockCanBeTurnedOnOnceABiometricIsSetUpAndOffWhateverThePhoneHasLeft() = runTest(dispatcher) {
    owner.means = UnlockMeans.NoBiometricSetUp
    appLock.cameOnScreen()
    val viewModel = createViewModel()
    assertFalse(viewModel.appLockSetting.value.canBeChanged)

    owner.means = UnlockMeans.UsableBiometric
    appLock.cameOnScreen()
    runCurrent()
    assertTrue(viewModel.appLockSetting.value.canBeChanged)

    viewModel.tapLock(turnOn = true)
    owner.answer(PromptAnswer.Confirmed)
    runCurrent()
    val lineByMeans = UnlockMeans.entries.associateWith { means ->
      owner.means = means
      appLock.cameOnScreen()
      runCurrent()
      assertTrue(viewModel.appLockSetting.value.canBeChanged)
      viewModel.appLockSetting.value.line
    }
    assertEquals(
      mapOf(
        UnlockMeans.UsableBiometric to Res.string.settings_lock_on_body,
        UnlockMeans.NoBiometricSetUp to Res.string.settings_lock_on_none_set_up_body,
        UnlockMeans.NoUsableBiometric to Res.string.settings_lock_on_none_usable_body,
        UnlockMeans.NoScreenLock to Res.string.settings_lock_on_no_screen_lock_body,
      ),
      lineByMeans,
    )
  }

  @Test
  fun withNoScreenLockOnlyAPhoneWithASensorIsToldToSetOneUp() = runTest(dispatcher) {
    owner.means = UnlockMeans.NoScreenLock
    val lineBySensor = listOf(true, false).associateWith { hasUsableSensor ->
      owner.hasUsableSensor = hasUsableSensor
      appLock.cameOnScreen()
      createViewModel().appLockSetting.value.line
    }

    assertEquals(
      mapOf(
        true to Res.string.settings_lock_off_none_set_up_body,
        false to Res.string.settings_lock_off_none_usable_body,
      ),
      lineBySensor,
    )
  }

  @Test
  fun aSecondTapWhileThePromptIsOpenAsksNoSecondTime() = runTest(dispatcher) {
    val viewModel = createViewModel()

    repeat(2) {
      viewModel.tapLock(turnOn = true)
      runCurrent()
    }
    owner.answer(PromptAnswer.Cancelled)
    runCurrent()

    assertEquals(1, owner.asks)
  }

  private fun createViewModel() = SettingsViewModel(
    medicationRepository,
    reminderNames,
    appLock,
    RestoreFileChooser(UnusedFilePicker, TabsNavigator()),
  )
}

private fun SettingsViewModel.tapLock(turnOn: Boolean) {
  if (turnOn) turnAppLockOn(TurnOnWords("Title", text = "Text", cancel = "Cancel")) else turnAppLockOff("Title")
}

private class InMemoryAppLockStorage : AppLockStorage {
  var canKeep = true

  override fun read() = KeptAppLock.Off

  override suspend fun keep(lock: KeptAppLock) = canKeep
}

private class AnsweringOwner : OwnerPrompt {
  var means = UnlockMeans.UsableBiometric
  var hasUsableSensor = true
  var asks = 0
    private set
  private val answers = Channel<PromptAnswer>(Channel.UNLIMITED)

  fun answer(answer: PromptAnswer) {
    answers.trySend(answer)
  }

  override fun unlockMeans() = means

  override fun isBiometricPossible() = hasUsableSensor

  override suspend fun askForBiometric(words: TurnOnWords) = nextAnswer()

  override suspend fun askForBiometricOrScreenLock(title: String) = nextAnswer()

  private suspend fun nextAnswer(): PromptAnswer {
    asks++
    return answers.receive()
  }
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
