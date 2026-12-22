package dev.marzahn.tabs.ui.backup

import androidx.lifecycle.ViewModelStore
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.SaveBackup
import dev.marzahn.tabs.ui.navigation.Settings
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private const val PASSWORD = "correct horse"

@OptIn(ExperimentalCoroutinesApi::class)
class SaveBackupViewModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val picker = FakeFilePicker()
  private val files = FakeBackupFiles()
  private val navigator = TabsNavigator().apply { attach(mutableListOf(Home, Settings, SaveBackup)) }

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aFileWithAPasswordIsEncryptedWithItAndItsSuggestedNameShowsNoDate() = runTest(dispatcher) {
    val viewModel = createViewModel()
    viewModel.enterPassword(PASSWORD)

    viewModel.chooseAndSaveTo(FakeDestination())

    assertEquals<List<BackupFileName>>(listOf(BackupFileName.WithPassword), picker.suggestedNames)
    assertEquals(listOf<String?>(PASSWORD), files.passwords)
    assertEquals(BackupSave.Saved(hasPassword = true), viewModel.save.value)
  }

  @Test
  fun noPasswordSavesWithoutTheOneTypedBeforeAndSuggestsTodaysDate() = runTest(dispatcher) {
    val viewModel = createViewModel()
    viewModel.changePassword("short")
    viewModel.selectChoice(PasswordChoice.NoPassword)

    viewModel.chooseAndSaveTo(FakeDestination())

    assertEquals<List<BackupFileName>>(
      listOf(BackupFileName.Dated(LocalDate(2026, 12, 14))),
      picker.suggestedNames,
    )
    assertEquals(listOf<String?>(null), files.passwords)
    assertEquals(BackupSave.Saved(hasPassword = false), viewModel.save.value)
  }

  @Test
  fun aPasswordThatIsTooShortOrRepeatedDifferentlyNeverOpensThePicker() = runTest(dispatcher) {
    val viewModel = createViewModel()
    val refused = listOf(
      Triple("", "", RepeatedPasswordError.Missing),
      Triple("7 chars", "7 chars", null),
      Triple("😀😀😀😀", "😀😀😀😀", null),
      Triple(PASSWORD, "", RepeatedPasswordError.Missing),
      Triple(PASSWORD, "Correct horse", RepeatedPasswordError.Different),
    )

    for ((password, repeated, repeatedError) in refused) {
      viewModel.changePassword(password)
      viewModel.changeRepeatedPassword(repeated)
      viewModel.chooseWhereToSave()
      runCurrent()
      assertEquals(password != PASSWORD, viewModel.form.value.isPasswordTooShort, password)
      assertEquals(repeatedError, viewModel.form.value.repeatedPasswordError, password)
    }

    assertTrue(picker.suggestedNames.isEmpty())
  }

  @Test
  fun closingThePickerKeepsTheFormAndSavesNothing() = runTest(dispatcher) {
    val viewModel = createViewModel()
    viewModel.enterPassword(PASSWORD)
    val before = viewModel.form.value

    viewModel.chooseWhereToSave()
    runCurrent()
    picker.answer(FileChoice.Closed)
    runCurrent()

    assertEquals(before, viewModel.form.value)
    assertEquals(BackupSave.None, viewModel.save.value)
    assertTrue(files.passwords.isEmpty())
  }

  @Test
  fun aSaveGoesOnAfterItsFormIsGoneAndAFormOpenedMeanwhileCanTryAgainWithTheSamePassword() = runTest(dispatcher) {
    val saver = BackupSaver(files)
    val firstForm = ViewModelStore()
    val viewModel = createViewModel(saver).also { firstForm.put("form", it) }
    viewModel.enterPassword(PASSWORD)
    files.gate = CompletableDeferred()
    files.failAt = FailAt.Writing
    viewModel.chooseAndSaveTo(FakeDestination())

    firstForm.clear()
    val reopened = createViewModel(saver)
    files.gate?.complete(Unit)
    runCurrent()
    reopened.showFailure(assertIs<BackupSave.NotSaved>(saver.save.value))
    assertEquals(BackupSave.None, saver.save.value)

    files.failAt = null
    reopened.chooseAndSaveTo(FakeDestination())

    assertEquals(listOf<String?>(PASSWORD), files.passwords)
    assertEquals(BackupSave.Saved(hasPassword = true), saver.save.value)
    assertEquals("", createViewModel(saver).form.value.password)
  }

  @Test
  fun aFailureWhileAnotherScreenIsInFrontOfTheFormWaitsForTodayOrSettings() = runTest(dispatcher) {
    val saver = BackupSaver(files)
    val viewModel = createViewModel(saver)
    viewModel.selectChoice(PasswordChoice.NoPassword)
    files.failAt = FailAt.Writing
    viewModel.chooseAndSaveTo(FakeDestination())
    val failure = assertIs<BackupSave.NotSaved>(viewModel.save.value)

    navigator.navigate(DoseAnswer(LocalDateTime(2026, 12, 14, 12, 0)))
    viewModel.showFailure(failure)

    assertNull(viewModel.form.value.failure)
    assertEquals<BackupSave>(failure, saver.save.value)
  }

  @Test
  fun aFormOpenedWithAnEarlierFailureStillToBeClosedLeavesItAndFollowsOnlyItsOwnSave() = runTest(dispatcher) {
    val saver = BackupSaver(files)
    val earlierForm = createViewModel(saver)
    earlierForm.selectChoice(PasswordChoice.NoPassword)
    files.failAt = FailAt.Writing
    earlierForm.chooseAndSaveTo(FakeDestination())
    val failure = assertIs<BackupSave.NotSaved>(saver.save.value)

    val viewModel = createViewModel(saver)
    runCurrent()
    assertEquals(BackupSave.None, viewModel.save.value)
    assertEquals<BackupSave>(failure, saver.save.value)

    viewModel.selectChoice(PasswordChoice.NoPassword)
    viewModel.chooseAndSaveTo(FakeDestination())
    assertEquals<BackupSave>(failure, viewModel.save.value)
  }

  private fun createViewModel(saver: BackupSaver = BackupSaver(files)) = SaveBackupViewModel(
    clock = FakeClock(Instant.parse("2026-12-14T12:00:00Z")),
    timeZoneProvider = { TimeZone.UTC },
    filePicker = picker,
    saver = saver,
    navigator = navigator,
  )

  context(scope: TestScope)
  private fun SaveBackupViewModel.chooseAndSaveTo(destination: FakeDestination) {
    chooseWhereToSave()
    scope.runCurrent()
    picker.answer(FileChoice.Chosen(destination))
    scope.runCurrent()
  }
}

private fun SaveBackupViewModel.enterPassword(password: String) {
  changePassword(password)
  changeRepeatedPassword(password)
}
