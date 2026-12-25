package dev.marzahn.tabs.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.ui.addmedication.AddMedicationEvent
import dev.marzahn.tabs.ui.addmedication.EditMedicationContent
import dev.marzahn.tabs.ui.addmedication.EditMedicationUiState
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.common.ScreenTopBar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SecondTapTest {
  private val edit = EditMedication(medicationId = 42L)
  private val backStack = mutableStateListOf<NavKey>(edit)
  private var closeRequests = 0

  @Test
  fun quickTapsOutOfStockDoNotReachEditMedicationsClose() = runComposeUiTest {
    showScreensWithoutAnimations()
    val back = openStock()

    repeat(3) { tap(back, millisSinceLastTap = 100) }

    onNodeWithText("Edit medication").assertExists()
    assertEquals(0, closeRequests)
  }

  @Test
  fun aLaterTapReachesEditMedicationsClose() = runComposeUiTest {
    showScreensWithoutAnimations()
    val back = openStock()

    tap(back)
    tap(back, millisSinceLastTap = 400)

    assertEquals(1, closeRequests)
  }

  @Test
  fun theFirstTapOnAnEditMedicationJustOpenedReachesItsClose() = runComposeUiTest {
    showScreensWithoutAnimations()

    tap(centerOf("Close"))

    assertEquals(1, closeRequests)
  }

  @Test
  fun aQuickTapOnAnotherScreenInBetweenLetsTheNextOneReachEditMedicationsClose() = runComposeUiTest {
    backStack += Medications
    showScreensWithoutAnimations()
    val back = openStock()
    val title = onNodeWithText("Stock").fetchSemanticsNode().boundsInRoot.center

    tap(back)
    tap(title, millisSinceLastTap = 100)
    backStack += edit
    waitForIdle()
    tap(back, millisSinceLastTap = 100)

    assertEquals(1, closeRequests)
  }

  private fun ComposeUiTest.showScreensWithoutAnimations() {
    val koin = koinApplication { modules(module { single { ScreenTitleFocus() } }) }
    setContent {
      KoinIsolatedContext(koin) {
        TabsTheme {
          Box(Modifier.keepSecondTapFromEditMedication(backStack)) {
            when (backStack.last()) {
              edit -> EditMedicationContent(
                uiState = EditMedicationUiState.Loading,
                is24Hour = true,
                snackbarHostState = SnackbarHostState(),
                onEvent = { if (it == AddMedicationEvent.RequestClose) closeRequests++ },
              )
              else -> key(backStack.last()) {
                ScreenTopBar(Res.string.stock_title, onBack = { backStack.popTopRoute() })
              }
            }
          }
        }
      }
    }
  }

  private fun ComposeUiTest.openStock(): Offset {
    backStack += Stock(edit.medicationId)
    waitForIdle()
    return centerOf("Back")
  }

  private fun ComposeUiTest.centerOf(label: String) =
    onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot.center

  private fun ComposeUiTest.tap(position: Offset, millisSinceLastTap: Long = 0) {
    onRoot().performTouchInput {
      advanceEventTime(millisSinceLastTap)
      click(position)
    }
    waitForIdle()
  }
}
