package dev.marzahn.tabs.android.backup

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.APP_UPDATE_TIMEOUT_MILLIS
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.reminders.ReminderIntents
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.backup.OpenedBackup
import dev.marzahn.tabs.logic.backup.RestoreFailures
import dev.marzahn.tabs.logic.backup.RestoreResult
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.backup.RestoredBackupNotices
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_close
import dev.marzahn.tabs.ui.resources.backup_restore_confirm
import dev.marzahn.tabs.ui.resources.backup_restore_confirm_title
import dev.marzahn.tabs.ui.resources.dose_answer_back
import dev.marzahn.tabs.ui.resources.dose_answer_empty_title
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.home_backup_restored
import dev.marzahn.tabs.ui.resources.home_nothing_restored
import dev.marzahn.tabs.ui.resources.settings_restore_backup
import dev.marzahn.tabs.ui.resources.settings_save_backup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.getPluralString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File

@RunWith(AndroidJUnit4::class)
class RestoreBackupInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val koin = GlobalContext.get()

  private val medicationRepository = koin.get<MedicationRepository>()

  private val file = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "restore.tabsbackup")

  @Before
  fun saveABackupThatTabsNoLongerHolds() {
    koin.get<FirstRunStorage>().markCompleted()
    runBlocking {
      val saved = medicationRepository.add(
        Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
      )
      koin.get<BackupFiles>().create(password = null) { file.outputStream() }
      medicationRepository.delete(saved.id)
    }
  }

  @After
  fun deleteWhatWasRestored() {
    file.delete()
    runBlocking { medicationsInTabs().forEach { medicationRepository.delete(it.id) } }
  }

  @Test
  fun aConfirmedBackupIsBackAndEndsOnToday() {
    whileConfirmingTheBackup {
      compose.click(hasText(text(Res.string.backup_restore_confirm)))
      compose.awaitNode(hasContentDescription(text(Res.string.home_action_settings)))
    }

    assertEquals(listOf("Examplin"), runBlocking { medicationsInTabs().map { it.name } })
  }

  @Test
  fun closingTheConfirmationTwiceInARowEndsInSettingsAndRestoresNothing() {
    whileConfirmingTheBackup {
      compose.awaitNode(hasContentDescription(text(Res.string.backup_close))).performTouchInput { doubleClick() }
      compose.awaitNode(hasText(text(Res.string.settings_save_backup)))
    }

    assertEquals(emptyList<Medication>(), runBlocking { medicationsInTabs() })
  }

  @Test
  fun aRestoreEndingBehindAnotherScreenLeavesOnlyTodayWhereTheNextSaveIsStored() {
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      compose.click(hasContentDescription(text(Res.string.home_action_settings)))
      compose.awaitNode(hasText(text(Res.string.settings_save_backup)))

      assertEquals(RestoreResult.Restored, restore(openedFile()))

      compose.awaitNode(hasContentDescription(text(Res.string.home_action_settings)))
      saveSamplex()

      scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { !scenario.state.isAtLeast(Lifecycle.State.STARTED) }
    }
    assertEquals(listOf("Examplin", "Samplex"), runBlocking { medicationsInTabs().map { it.name } })
  }

  @Test
  fun aReminderTappedAfterARestoreOpensItsDosesOverTodayWhereTheNextSaveIsStored() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intentMatchingAReminderTap = Intent(context, MainActivity::class.java)
    ActivityScenario.launch<MainActivity>(intentMatchingAReminderTap).use { scenario ->
      compose.click(hasContentDescription(text(Res.string.home_action_settings)))
      compose.awaitNode(hasText(text(Res.string.settings_save_backup)))
      scenario.moveToState(Lifecycle.State.CREATED)
      assertEquals(RestoreResult.Restored, restore(openedFile()))
      koin.get<RestoredBackupNotices>().post(medicationCount = 1, remindersAreSet = true)
      runFramesUntilTodayReplacesTheOldScreens()

      ReminderIntents.openDoseAnswerPendingIntent(context, LocalDateTime(2026, 12, 15, 9, 0)).send()
      compose.awaitNode(hasText(text(Res.string.dose_answer_empty_title)))
      saveSamplex()

      compose.click(hasContentDescription(text(Res.string.dose_answer_back)))
      compose.awaitNode(hasContentDescription(text(Res.string.home_action_settings)))
      compose.awaitNode(hasText(runBlocking { getPluralString(Res.plurals.home_backup_restored, 1, 1) }))
    }
    assertEquals(listOf("Examplin", "Samplex"), runBlocking { medicationsInTabs().map { it.name } })
  }

  @Test
  fun todaySaysThatARestoreFailedUntilThatIsClosed() {
    val failures = koin.get<RestoreFailures>()
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      val incomplete = openedFile().apply { close() }
      assertEquals(RestoreResult.NothingRestored, restore(incomplete))
      compose.awaitNode(hasText(text(Res.string.home_nothing_restored)))

      scenario.recreate()
      compose.awaitNode(hasText(text(Res.string.home_nothing_restored)))
      assertNotNull(failures.unsaid.value)

      compose.click(hasContentDescription("Dismiss"))
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { failures.unsaid.value == null }
    }
  }

  private fun openedFile(): OpenedBackup = runBlocking {
    val result = koin.get<BackupFiles>().open({ file.inputStream() }, password = null)
    (result as BackupOpenResult.Opened).backup
  }

  private fun restore(backup: OpenedBackup): RestoreResult = runBlocking { koin.get<BackupFiles>().restore(backup) }

  private fun runFramesUntilTodayReplacesTheOldScreens() {
    val navigator = koin.get<TabsNavigator>()
    compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { navigator.currentRoute == Home }
  }

  private fun saveSamplex() = runBlocking {
    medicationRepository.add(
      Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true),
    )
  }

  private fun whileConfirmingTheBackup(block: () -> Unit) {
    ActivityScenario.launch(MainActivity::class.java).use {
      compose.click(hasContentDescription(text(Res.string.home_action_settings)))
      whileFilePickerAnswersWith(file, IntentFilter(Intent.ACTION_OPEN_DOCUMENT).apply { addDataType("*/*") }) {
        compose.click(hasText(text(Res.string.settings_restore_backup)))
        compose.awaitNode(hasText(text(Res.string.backup_restore_confirm_title)))
      }
      block()
    }
  }

  private suspend fun medicationsInTabs(): List<Medication> = medicationRepository.observeAll().first()
}
