package dev.marzahn.tabs.android.backup

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.APP_UPDATE_TIMEOUT_MILLIS
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.lock.FakeOwnerPrompt
import dev.marzahn.tabs.android.reminders.ReminderIntents
import dev.marzahn.tabs.android.reminders.launchTabsWithIntentMatchingAReminderTap
import dev.marzahn.tabs.android.settings.openSettings
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.lock.KeptAppLock
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.backup.BackupSaveRecords
import dev.marzahn.tabs.ui.backup.BackupSaver
import dev.marzahn.tabs.ui.backup.FileLeft
import dev.marzahn.tabs.ui.backup.SaveRemains
import dev.marzahn.tabs.ui.backup.UnfinishedSave
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_choose_place
import dev.marzahn.tabs.ui.resources.backup_cut_off_notice
import dev.marzahn.tabs.ui.resources.backup_no_password
import dev.marzahn.tabs.ui.resources.backup_not_saved_notice
import dev.marzahn.tabs.ui.resources.backup_not_saved_title
import dev.marzahn.tabs.ui.resources.backup_password
import dev.marzahn.tabs.ui.resources.backup_repeated_password
import dev.marzahn.tabs.ui.resources.backup_saved
import dev.marzahn.tabs.ui.resources.backup_saved_with_password
import dev.marzahn.tabs.ui.resources.dose_answer_go_to_today
import dev.marzahn.tabs.ui.resources.lock_title
import dev.marzahn.tabs.ui.resources.settings_save_backup
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import java.io.File

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SaveBackupInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val koin = GlobalContext.get()

  private val context = ApplicationProvider.getApplicationContext<Context>()

  private val medicationRepository = koin.get<MedicationRepository>()

  private lateinit var medication: Medication

  @Before
  fun setUp() {
    koin.get<FirstRunStorage>().markCompleted()
    medication = runBlocking {
      medicationRepository.add(
        Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
      )
    }
  }

  @After
  fun tearDown() {
    runBlocking { medicationRepository.delete(medication.id) }
  }

  @Test
  fun aFailedSaveIsToldOnTodayWhenAReminderOpensOverItsUnansweredDialog() {
    launchTabsWithIntentMatchingAReminderTap().use { activity ->
      openSaveForm()
      compose.click(hasText(text(Res.string.backup_no_password)))
      whileFilePickerAnswersWith(File(context.cacheDir, "missing/new.tabsbackup")) {
        compose.click(hasText(text(Res.string.backup_choose_place)))
        compose.awaitNode(hasText(text(Res.string.backup_not_saved_title)))
      }
      activity.recreate()
      compose.awaitNode(hasText(text(Res.string.backup_not_saved_title)))

      ReminderIntents.openDoseAnswerPendingIntent(context, LocalDateTime(2026, 12, 14, 8, 0)).send()
      compose.click(hasText(text(Res.string.dose_answer_go_to_today)))
      compose.awaitNode(hasText(text(Res.string.backup_not_saved_notice), substring = true))
    }
  }

  @Test
  fun aBackupSavedFromTodayOverALongerFileOpensAgainWithItsPassword() {
    val longerFile = File(context.cacheDir, "older.tabsbackup")
    longerFile.writeBytes(ByteArray(LONGER_FILE_BYTES))

    ActivityScenario.launch(MainActivity::class.java).use {
      openSaveForm()
      type(PASSWORD, Res.string.backup_password)
      type(PASSWORD, Res.string.backup_repeated_password)
      whileFilePickerAnswersWith(longerFile) {
        compose.click(hasText(text(Res.string.backup_choose_place)))
        compose.awaitNode(hasText(text(Res.string.backup_saved_with_password)))
      }
    }

    val opened = runBlocking { koin.get<BackupFiles>().open({ longerFile.inputStream() }, PASSWORD) }
    assertEquals(1, (opened as BackupOpenResult.Opened).backup.use { it.medicationCount })
  }

  @Test
  fun aBackupSavedWhileTabsIsLockedIsToldAfterUnlocking() {
    val owner = FakeOwnerPrompt()
    koin.loadModules(listOf(module { single<OwnerPrompt> { owner } }))
    runBlocking { koin.get<AppLockStorage>().keep(KeptAppLock.On) }
    owner.answer(PromptAnswer.Confirmed)
    val saved = hasText(text(Res.string.backup_saved))

    ActivityScenario.launch(MainActivity::class.java).use {
      openSaveForm()
      compose.click(hasText(text(Res.string.backup_no_password)))
      whileFilePickerAnswersWith(File(context.cacheDir, "locked.tabsbackup")) {
        compose.click(hasText(text(Res.string.backup_choose_place)))
        koin.get<BiometricAppLock>().lock()
        compose.awaitNode(hasText(text(Res.string.lock_title)))
        compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { koin.get<BackupSaver>().save.value is BackupSave.Saved }
      }
      compose.onNode(saved).assertDoesNotExist()

      owner.answer(PromptAnswer.Confirmed)
      compose.awaitNode(saved)
    }
  }

  @Test
  fun aSaveCutOffByAStopIsToldWhenTabsOpensUntilItsMessageIsClosed() {
    val place = Uri.fromFile(File(context.cacheDir, "unfinished.tabsbackup")).toString()
    koin.get<BackupSaveRecords>().write(UnfinishedSave(place, sizeBefore = 0, hasBegunWriting = true))
    val cutOff = hasText(text(Res.string.backup_cut_off_notice), substring = true)

    ActivityScenario.launch(MainActivity::class.java).use {
      compose.awaitNode(cutOff)
      assertEquals(
        BackupSave.CutOff(SaveRemains(fileLeft = FileLeft.Incomplete)),
        koin.get<BackupSaveRecords>().read(),
      )
      compose.click(hasContentDescription("Dismiss", substring = true))
      compose.waitUntilDoesNotExist(cutOff, APP_UPDATE_TIMEOUT_MILLIS)
    }

    assertNull(koin.get<BackupSaveRecords>().read())
  }

  private fun openSaveForm() {
    compose.openSettings()
    compose.awaitNode(hasText(text(Res.string.settings_save_backup))).performScrollTo().performClick()
  }

  private fun whileFilePickerAnswersWith(file: File, block: () -> Unit) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val filePicker = instrumentation.addMonitor(
      IntentFilter(Intent.ACTION_CREATE_DOCUMENT).apply { addDataType("application/octet-stream") },
      ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))),
      true,
    )
    try {
      block()
    } finally {
      instrumentation.removeMonitor(filePicker)
    }
  }

  private fun type(password: String, field: StringResource) {
    compose.awaitNode(hasText(text(field)) and hasSetTextAction()).performTextInput(password)
  }

  private companion object {
    const val PASSWORD = "correct horse"
    const val LONGER_FILE_BYTES = 1024 * 1024
  }
}
