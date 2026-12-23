package dev.marzahn.tabs.android.backup

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.backup.RestoreResult
import dev.marzahn.tabs.ui.App
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.settings_save_backup
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.ByteArrayOutputStream

private typealias SavedState = Map<String, List<Any?>>

@RunWith(AndroidJUnit4::class)
class ReopenedAfterARestoreInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val koin = GlobalContext.get()

  @Before
  fun completeTheFirstRun() = koin.get<FirstRunStorage>().markCompleted()

  @Test
  fun screensSavedBeforeARestoreComeBackOnlyUntilTheRestore() {
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      val opened = scenario.openTabsFrom(savedState = null)
      compose.click(hasContentDescription(text(Res.string.home_action_settings)))
      compose.awaitNode(hasText(text(Res.string.settings_save_backup)))
      val savedInSettings = scenario.closeTabs(opened)

      val reopened = scenario.openTabsFrom(savedInSettings)
      compose.awaitNode(hasText(text(Res.string.settings_save_backup)))
      scenario.closeTabs(reopened)

      restoreWhatTabsHolds()

      scenario.openTabsFrom(savedInSettings)
      compose.awaitNode(hasContentDescription(text(Res.string.home_action_settings)))
    }
  }

  private fun ActivityScenario<MainActivity>.openTabsFrom(savedState: SavedState?): SaveableStateRegistry {
    val registry = SaveableStateRegistry(savedState) { true }
    onActivity {
      it.setContent {
        CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { App() }
      }
    }
    return registry
  }

  private fun ActivityScenario<MainActivity>.closeTabs(registry: SaveableStateRegistry): SavedState {
    lateinit var saved: SavedState
    onActivity {
      saved = registry.performSave()
      it.setContent {}
    }
    compose.waitForIdle()
    return saved
  }

  private fun restoreWhatTabsHolds() = runBlocking {
    val backups = koin.get<BackupFiles>()
    val file = ByteArrayOutputStream().also { backups.create(password = null) { it } }.toByteArray()
    val opened = backups.open({ file.inputStream() }, password = null) as BackupOpenResult.Opened
    assertEquals(RestoreResult.Restored, backups.restore(opened.backup))
  }
}
