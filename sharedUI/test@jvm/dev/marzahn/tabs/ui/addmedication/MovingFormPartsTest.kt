package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.navigation.AnimationsOff
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val FRAMES_OF_A_CHANGE = 60
private const val END_OF_THE_FORM = "End of the form"

@OptIn(ExperimentalTestApi::class)
class MovingFormPartsTest {
  private var form by mutableStateOf(
    AddMedicationUiState(
      initialStartDate = LocalDate(2026, 12, 23),
      form = MedicationForm.Tablet,
      unit = "tablet",
      times = List(3) { TimeEntryUiState(id = it) },
      nextEntryId = 3,
    ),
  )

  @Test
  fun theFieldBeingTypedInStaysInViewWhileATimeAboveItGoes() = runComposeUiTest {
    showSchedule()
    onAllNodes(hasText("Amount"))[2].performScrollTo().performTextInput("2")

    val heights = duringEachFrameOf({ reduce(AddMedicationEvent.RemoveTime(0)) }) {
      onNodeWithText("2").fetchSemanticsNode().boundsInRoot.height
    }

    assertEquals(1, heights.distinct().size, "The field was cut off: $heights")
    onNodeWithText("2").assertIsFocused()
  }

  @Test
  fun aTimeAddedOpensStepByStep() = runComposeUiTest {
    showSchedule()

    assertTrue(formHeightsDuring { reduce(AddMedicationEvent.AddTime) }.distinct().size > 2)
  }

  @Test
  fun withAnimationsOffEveryPartComesAndGoesAtOnce() =
    runComposeUiTest(ComposeUiTestConfig(effectContext = AnimationsOff)) {
      showSchedule()
      val changes = listOf(
        AddMedicationEvent.AddTime,
        AddMedicationEvent.RemoveTime(0),
        AddMedicationEvent.ScheduleKindSelected(isAsNeeded = true),
        AddMedicationEvent.ScheduleKindSelected(isAsNeeded = false),
      )

      for (change in changes) {
        val heightBefore = formHeight()
        val heights = formHeightsDuring { reduce(change) }.drop(1).distinct()

        assertEquals(1, heights.size, "The form still moved after $change: $heights")
        assertNotEquals(heightBefore, heights.single(), "The form didn't change after $change")
      }
    }

  private fun ComposeUiTest.showSchedule() = setContent {
    TabsTheme {
      Box(Modifier.requiredSize(width = 400.dp, height = 300.dp)) {
        FormScrollColumn(PaddingValues()) {
          WhenAndScheduleSections(form.isAsNeeded, { reduce(AddMedicationEvent.ScheduleKindSelected(it)) }) {
            ScheduleSection(form, testFormContext(::reduce), onPickTime = {}, modifier = it)
          }
          Text(END_OF_THE_FORM)
        }
      }
    }
  }

  private fun ComposeUiTest.formHeightsDuring(change: () -> Unit): List<Float> =
    duringEachFrameOf(change) { formHeight() }

  private fun ComposeUiTest.formHeight(): Float {
    val end = onNodeWithText(END_OF_THE_FORM).fetchSemanticsNode().positionInRoot.y
    return end - onNodeWithText("As needed").fetchSemanticsNode().positionInRoot.y
  }

  private fun ComposeUiTest.duringEachFrameOf(change: () -> Unit, measure: () -> Float): List<Float> {
    waitForIdle()
    mainClock.autoAdvance = false
    change()
    return List(FRAMES_OF_A_CHANGE) {
      mainClock.advanceTimeByFrame()
      measure()
    }
  }

  private fun reduce(event: AddMedicationEvent) {
    form = form.after(event)
  }
}
