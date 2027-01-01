package dev.marzahn.tabs.ui.backup

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.common.asOnlyLayer
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class BackupSaveSnackbarEffectTest {
  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aFailedBackupIsSaidOnAScreenWithOneSnackbarHostUntilItIsClosed() = runComposeUiTest {
    var save by mutableStateOf<BackupSave>(BackupSave.NotSaved(SaveRemains()))
    setContent {
      TabsTheme {
        val snackbars = remember { SnackbarHostState() }
        TabsSnackbarHost(snackbars)
        BackupSaveSnackbarEffect(save, snackbars.asOnlyLayer(), onAcknowledge = { save = BackupSave.None })
      }
    }
    onNodeWithText("No backup was saved.", substring = true).assertIsDisplayed()

    onNodeWithContentDescription("Dismiss").performClick()
    waitForIdle()

    onNodeWithText("No backup was saved.", substring = true).assertDoesNotExist()
    assertEquals(BackupSave.None, save)
  }
}
