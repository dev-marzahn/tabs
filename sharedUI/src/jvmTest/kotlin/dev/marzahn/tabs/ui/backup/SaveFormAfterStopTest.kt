package dev.marzahn.tabs.ui.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SaveFormAfterStopTest {
  private val dispatcher = StandardTestDispatcher()
  private val harness = BackupSaveHarness(dispatcher)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aFormBroughtBackTellsTheSaveBeforeTheStopApartFromItsOwn() = runTest(dispatcher) {
    val saved = BackupSave.Saved(hasPassword = false)
    val cutOff = BackupSave.CutOff(SaveRemains())

    for ((record, told) in listOf(saved to saved, UnfinishedSave("place") to cutOff)) {
      harness.records.record = record
      val form = harness.form(harness.saver().apply { recoverAfterStop() })
      runCurrent()

      assertEquals(BackupSave.FromBeforeStop(told), form.saveBeforeStop.value)
      assertEquals(BackupSave.None, form.save.value)
    }
  }

  @Test
  fun thePickerStaysClosedWhileAnUnfinishedFileIsDeleted() = runTest(dispatcher) {
    harness.records.record = UnfinishedSave("place")
    val form = harness.form(harness.saver().apply { recoverAfterStop() })
    form.selectChoice(PasswordChoice.NoPassword)

    form.chooseWhereToSave()
    runCurrent()

    assertTrue(harness.picker.suggestedNames.isEmpty())
  }
}
