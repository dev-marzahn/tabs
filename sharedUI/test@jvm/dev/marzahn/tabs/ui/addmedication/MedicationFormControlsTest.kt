package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MedicationFormControlsTest {
  private var form by mutableStateOf(AddMedicationUiState(initialStartDate = LocalDate(2026, 12, 23)))

  @Test
  fun typingInTheSearchFindsAMedicationAndClearingItKeepsTheFocus() = runComposeUiTest {
    val samplex = CatalogueEntry("Samplex", strength = "10 mg", MedicationForm.Tablet, packSizes = emptyList())
    val query = TextFieldState()
    setContent {
      ProvideScreenTitleFocus {
        TabsTheme { FindMedication(query, search = { listOf(samplex) }, onChoose = {}) }
      }
    }
    val searchField = onNode(hasSetTextAction())

    searchField.assertIsFocused().performTextInput("samp")

    onNodeWithText("10 mg · Tablet").assertExists()
    val state = searchField.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
    assertTrue(state.isNullOrEmpty(), "A screen reader also says: $state")

    onNodeWithContentDescription("Clear search").performClick()

    searchField.assertIsFocused()
    assertEquals("", query.text.toString())
    onNodeWithText("10 mg · Tablet").assertDoesNotExist()
  }

  @Test
  fun pickingAFormFromTheMenuFillsTheFieldAndClosesTheMenu() = runComposeUiTest {
    setContent {
      TabsTheme { MedicationSection(form, testFormContext(::reduce)) }
    }

    onNodeWithText("Form").performClick()
    onNodeWithText("Capsule").performClick()

    assertEquals(MedicationForm.Capsule, form.form)
    onNode(hasText("Form") and hasText("Capsule")).assertExists()
    onNodeWithText("Tablet").assertDoesNotExist()
  }

  @Test
  fun aDayIsSelectedAndUnselectedByTappingIt() = runComposeUiTest {
    setContent {
      TabsTheme { DaysSection(form, testFormContext(::reduce)) }
    }
    val monday = onNodeWithContentDescription("Monday")

    onNodeWithText("Some days").performClick()
    monday.assert(hasStateDescription("not selected")).performClick()
    monday.assert(hasStateDescription("selected")).performClick()
    monday.assert(hasStateDescription("not selected"))
  }

  @Test
  fun theSpaceBarOpensTheTimePicker() = runComposeUiTest {
    val timesPicked = mutableListOf<Int>()
    setContent {
      TabsTheme { ScheduleSection(form, testFormContext(), onPickTime = { timesPicked += it }) }
    }

    onNodeWithText("Time").requestFocus().performKeyInput { pressKey(Key.Spacebar) }

    assertEquals(listOf(form.times.single().id), timesPicked)
  }

  private fun reduce(event: AddMedicationEvent) {
    form = form.after(event)
  }
}
