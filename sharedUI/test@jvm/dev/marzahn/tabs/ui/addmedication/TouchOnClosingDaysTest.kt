package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FRAMES_UNTIL_HALF_OPEN = 6
private const val SWIPE = 80f

@OptIn(ExperimentalTestApi::class)
class TouchOnClosingDaysTest {
  private var form by mutableStateOf(
    AddMedicationUiState(initialStartDate = LocalDate(2026, 12, 23), dayPatternMode = DayPatternMode.SomeDays),
  )

  @Test
  fun aFieldTakesATapWhileItOpensInThePlaceOfTheDays() = runComposeUiTest {
    setContent { TabsTheme { DaysSection(form, testFormContext(::reduce)) } }
    val days = onNodeWithContentDescription("Monday").fetchSemanticsNode().boundsInRoot
    mainClock.autoAdvance = false

    onNodeWithText("Every few days").performClick()
    repeat(FRAMES_UNTIL_HALF_OPEN) { mainClock.advanceTimeByFrame() }
    val field = onNodeWithText("Every … days").fetchSemanticsNode().boundsInRoot
    onRoot().performTouchInput { click(Offset(field.center.x, days.bottom - 1f)) }
    mainClock.autoAdvance = true

    onNodeWithText("Every … days").assertIsFocused()
    assertEquals(emptySet(), form.selectedWeekdays)
  }

  @Test
  fun daysThatAreClosingTakeNoTap() = runComposeUiTest {
    setContent { TabsTheme { DaysSection(form, testFormContext(::reduce)) } }
    val monday = onNodeWithContentDescription("Monday").fetchSemanticsNode().boundsInRoot
    mainClock.autoAdvance = false

    onNodeWithText("Every day").performClick()
    mainClock.advanceTimeByFrame()
    mainClock.advanceTimeByFrame()
    onRoot().performTouchInput { click(monday.topCenter + Offset(0f, 1f)) }
    mainClock.autoAdvance = true

    waitForIdle()
    assertEquals(emptySet(), form.selectedWeekdays)
  }

  @Test
  fun aSwipeThatStartsOnDaysThatAreClosingFlingsTheForm() = runComposeUiTest {
    setContent {
      TabsTheme {
        Box(Modifier.requiredSize(width = 400.dp, height = 300.dp)) {
          FormScrollColumn(PaddingValues()) {
            DaysSection(form, testFormContext(::reduce))
            Box(Modifier.height(5000.dp))
          }
        }
      }
    }
    val monday = onNodeWithContentDescription("Monday").fetchSemanticsNode().boundsInRoot.center
    mainClock.autoAdvance = false

    onNodeWithText("Every day").performClick()
    mainClock.advanceTimeByFrame()
    mainClock.advanceTimeByFrame()
    onRoot().performTouchInput { swipe(monday, monday - Offset(0f, SWIPE), durationMillis = 80) }
    val topAtRelease = daysTop()
    mainClock.autoAdvance = true

    waitForIdle()
    val fling = topAtRelease - daysTop()
    assertTrue(fling > SWIPE, "The form moved only $fling px after the finger left")
  }

  private fun ComposeUiTest.daysTop(): Float = onNodeWithText("Every day").fetchSemanticsNode().positionInRoot.y

  private fun reduce(event: AddMedicationEvent) {
    form = form.after(event)
  }
}
