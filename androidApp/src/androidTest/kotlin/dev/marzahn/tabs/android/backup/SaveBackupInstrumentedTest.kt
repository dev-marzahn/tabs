package dev.marzahn.tabs.android.backup

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.reminders.ReminderIntents
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.backup.BackupSaveRecords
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
import dev.marzahn.tabs.ui.resources.backup_saved_with_password
import dev.marzahn.tabs.ui.resources.dose_answer_go_to_today
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.settings_save_backup
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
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
    ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use { activity ->
      openSaveForm()
      click(hasText(text(Res.string.backup_no_password)))
      whileFilePickerAnswersWith(File(context.cacheDir, "missing/new.tabsbackup")) {
        click(hasText(text(Res.string.backup_choose_place)))
        compose.waitUntilExactlyOneExists(hasText(text(Res.string.backup_not_saved_title)), TIMEOUT_MILLIS)
      }
      activity.recreate()
      compose.waitUntilExactlyOneExists(hasText(text(Res.string.backup_not_saved_title)), TIMEOUT_MILLIS)

      ReminderIntents.openDoseAnswerPendingIntent(context, LocalDateTime(2026, 12, 14, 8, 0)).send()
      click(hasText(text(Res.string.dose_answer_go_to_today)))
      compose.waitUntilExactlyOneExists(
        hasText(text(Res.string.backup_not_saved_notice), substring = true),
        TIMEOUT_MILLIS,
      )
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
        click(hasText(text(Res.string.backup_choose_place)))
        compose.waitUntilExactlyOneExists(hasText(text(Res.string.backup_saved_with_password)), TIMEOUT_MILLIS)
      }
    }

    val opened = runBlocking { koin.get<BackupFiles>().open({ longerFile.inputStream() }, PASSWORD) }
    assertEquals(1, (opened as BackupOpenResult.Opened).backup.use { it.medicationCount })
  }

  @Test
  fun aSaveCutOffByAStopIsToldWhenTabsOpensUntilItsMessageIsClosed() {
    val place = Uri.fromFile(File(context.cacheDir, "unfinished.tabsbackup")).toString()
    koin.get<BackupSaveRecords>().write(UnfinishedSave(place, sizeBefore = 0, hasBegunWriting = true))
    val cutOff = hasText(text(Res.string.backup_cut_off_notice), substring = true)

    ActivityScenario.launch(MainActivity::class.java).use {
      compose.waitUntilExactlyOneExists(cutOff, TIMEOUT_MILLIS)
      assertEquals(
        BackupSave.CutOff(SaveRemains(fileLeft = FileLeft.Incomplete)),
        koin.get<BackupSaveRecords>().read(),
      )
      click(hasContentDescription("Dismiss", substring = true))
      compose.waitUntilDoesNotExist(cutOff, TIMEOUT_MILLIS)
    }

    assertNull(koin.get<BackupSaveRecords>().read())
  }

  private fun openSaveForm() {
    click(hasContentDescription(text(Res.string.home_action_settings)))
    click(hasText(text(Res.string.settings_save_backup)))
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

  private fun click(matcher: SemanticsMatcher) {
    compose.waitUntilExactlyOneExists(matcher, TIMEOUT_MILLIS)
    compose.onNode(matcher).performClick()
  }

  private fun type(password: String, field: StringResource) {
    val matcher = hasText(text(field)) and hasSetTextAction()
    compose.waitUntilExactlyOneExists(matcher, TIMEOUT_MILLIS)
    compose.onNode(matcher).performTextInput(password)
  }

  private fun text(resource: StringResource): String = runBlocking { getString(resource) }

  private companion object {
    const val PASSWORD = "correct horse"
    const val LONGER_FILE_BYTES = 1024 * 1024
    const val TIMEOUT_MILLIS = 15_000L
  }
}
