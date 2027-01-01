package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.navigation.AnimationsOff
import dev.marzahn.tabs.ui.navigation.FRAME_MILLIS
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.navigation.assertBetween
import dev.marzahn.tabs.ui.navigation.assertClose
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class MovingMedicationRowsTest {
  private val medications = List(8) { index ->
    Medication(
      id = index + 1L,
      name = "Examplin $index",
      strength = null,
      form = MedicationForm.Tablet,
      unit = "tablet",
      isAsNeeded = true,
    )
  }
  private var archived by mutableStateOf(setOf(medications.last()))

  @Test
  fun anArchivedRowMovesToItsNewPlaceAndBackWhenRestored() = runWithList {
    val oldTop = topOf("Examplin 1")
    archived += medications[1]
    advance(MID_CHANGE_MILLIS)
    val onItsWay = topOf("Examplin 1")
    advanceToTheEnd()
    val newTop = topOf("Examplin 1")
    assertBetween(oldTop, newTop, onItsWay)
    onNodeWithContentDescription("Restore Examplin 1").assertIsDisplayed()

    archived -= medications[1]
    advance(MID_CHANGE_MILLIS)
    assertBetween(oldTop, newTop, topOf("Examplin 1"))
    advanceToTheEnd()
    assertClose(oldTop, topOf("Examplin 1"))
    onNodeWithContentDescription("Restore Examplin 1").assertDoesNotExist()
  }

  @Test
  fun theListStaysWhereItIsWhenItsFirstRowIsArchived() = runWithList(height = 300) {
    val firstTop = topOf("Examplin 0")
    archived += medications[0]
    advanceToTheEnd()
    assertClose(firstTop, topOf("Examplin 1"))
  }

  @Test
  fun theListStaysAtItsTopWhenTheRowJustArchivedIsRestoredThere() = runWithList(height = 300) {
    val firstTop = topOf("Examplin 0")
    archived += medications[0]
    advanceToTheEnd()

    archived -= medications[0]
    advanceToTheEnd()
    assertClose(firstTop, topOf("Examplin 0"))
  }

  @Test
  fun withAnimationsOffARowIsInItsNewPlaceAtOnce() = runWithList(AnimationsOff) {
    archived += medications[1]
    advance(SWITCH_MILLIS)
    val atOnce = topOf("Examplin 1")
    advanceToTheEnd()
    assertClose(topOf("Examplin 1"), atOnce)
  }

  private fun runWithList(
    effectContext: CoroutineContext = EmptyCoroutineContext,
    height: Int = 900,
    test: ComposeUiTest.() -> Unit,
  ) = runComposeUiTest(ComposeUiTestConfig(effectContext = effectContext)) {
    mainClock.autoAdvance = false
    setContent {
      TabsTheme {
        MedicationsList(
          state = content(),
          is24Hour = true,
          actions = MedicationRowActions(onEdit = {}, onRestore = {}),
          modifier = Modifier.fillMaxWidth().requiredHeight(height.dp),
        )
      }
    }
    advance(FRAME_MILLIS)
    test()
  }

  private fun content() = MedicationsUiState.Content(
    active = (medications - archived).map {
      ActiveMedicationItem(it, ActiveMedicationSchedule.AsNeeded, stockLevel = null, isStockLow = false)
    },
    archived = medications.filter { it in archived }.map { ArchivedMedicationItem(it, LocalDate(2026, 12, 15)) },
    restoringIds = emptySet(),
  )

  private fun ComposeUiTest.topOf(name: String): Float =
    onNode(hasContentDescription("$name,", substring = true)).fetchSemanticsNode().positionInRoot.y
}
