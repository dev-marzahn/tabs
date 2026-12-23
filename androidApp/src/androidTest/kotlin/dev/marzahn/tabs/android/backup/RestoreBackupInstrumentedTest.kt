package dev.marzahn.tabs.android.backup

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_close
import dev.marzahn.tabs.ui.resources.backup_restore_confirm
import dev.marzahn.tabs.ui.resources.backup_restore_confirm_title
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.settings_restore_backup
import dev.marzahn.tabs.ui.resources.settings_save_backup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
    koin.get<ScreenWrites>().onlyRestoredDataIsOnScreen()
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
