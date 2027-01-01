package dev.marzahn.tabs.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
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
import dev.marzahn.tabs.ui.addmedication.MedicationFormHost
import dev.marzahn.tabs.ui.common.ScreenTopBar
import dev.marzahn.tabs.ui.common.collapsingUnlessSmallScrollBehavior
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_title
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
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
  fun quickTapsOutOfTheRefillFormStayOnStock() = runComposeUiTest {
    val stock = Stock(edit.medicationId)
    backStack += listOf(stock, AddRefill(edit.medicationId))
    showScreensWithoutAnimations()

    repeat(2) { tap(centerOf("Back"), millisSinceLastTap = 100) }

    assertEquals(listOf<NavKey>(edit, stock), backStack.toList())
  }

  @Test
  fun aQuickSecondTapOnAScreenThatWentToTodayDoesNotReachToday() = runComposeUiTest {
    var tapsOnToday = 0
    backStack[0] = DoseAnswer(LocalDateTime(2026, 12, 15, 8, 0))
    setContent {
      Box(Modifier.fillMaxSize().keepSecondTapFromScreenBeneath(backStack)) {
        Box(Modifier.fillMaxSize().clickable { if (backStack[0] == Home) tapsOnToday++ else backStack[0] = Home })
      }
    }

    repeat(2) { tap(Offset(x = 10f, y = 10f), millisSinceLastTap = 100) }
    assertEquals(0, tapsOnToday)

    tap(Offset(x = 10f, y = 10f), millisSinceLastTap = 400)
    assertEquals(1, tapsOnToday)
  }

  @Test
  fun quickTapsOutOfARefillFromTodayStayOnToday() = runComposeUiTest {
    backStack.clear()
    backStack += listOf(Home, AddRefill(edit.medicationId, openedFromToday = true))
    showScreensWithoutAnimations()

    repeat(2) { tap(centerOf("Back"), millisSinceLastTap = 100) }

    assertEquals(listOf<NavKey>(Home), backStack.toList())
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

  @OptIn(ExperimentalMaterial3Api::class)
  private fun ComposeUiTest.showScreensWithoutAnimations() {
    setContent {
      ProvideScreenTitleFocus {
        TabsTheme {
          Box(Modifier.keepSecondTapFromScreenBeneath(backStack)) {
            when (backStack.last()) {
              edit -> MedicationFormHost(
                title = "Edit medication",
                form = null,
                snackbarHostState = SnackbarHostState(),
                onEvent = { if (it == AddMedicationEvent.RequestClose) closeRequests++ },
              ) { _, _ -> }
              else -> key(backStack.last()) {
                ScreenTopBar(
                  title = Res.string.stock_title,
                  onBack = { backStack.popTopRoute() },
                  scrollBehavior = collapsingUnlessSmallScrollBehavior(),
                )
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
