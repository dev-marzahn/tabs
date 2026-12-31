package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

private const val LARGE_FONT_SCALE = 2f

@OptIn(ExperimentalTestApi::class)
class FirstWrongFieldTest {
  private val today = LocalDate(2026, 12, 23)
  private val snackbarHostState = SnackbarHostState()
  private var form by mutableStateOf(AddMedicationUiState(initialStartDate = today))

  @Test
  fun savingWithoutANameGoesBackUpToTheWholeNameField() = runComposeUiTest {
    showForm { AddMedicationContent(form, is24Hour = true, snackbarHostState, ::onEvent) }

    saveFromTheEndOfTheForm(lastText = "Ends (optional)", fieldAbove = "Name")

    onNodeWithText("Name").assertIsFocused().assertIsWhollyInView()
  }

  @Test
  fun savingWithoutAFormGoesBackUpToTheWholeFormField() = runComposeUiTest {
    form = form.copy(name = "Examplin")
    showForm { AddMedicationContent(form, is24Hour = true, snackbarHostState, ::onEvent) }

    saveFromTheEndOfTheForm(lastText = "Ends (optional)", fieldAbove = "Form")

    onNodeWithText("Form").assertIsFocused().assertIsWhollyInView()
  }

  @Test
  fun savingAnEndDateBeforeTheStartDateGoesBackUpToBothDates() = runComposeUiTest {
    form = examplinEndingBeforeItStarts()
    showForm(LARGE_FONT_SCALE) {
      EditMedicationContent(EditMedicationUiState.Ready(form), is24Hour = true, snackbarHostState, ::onEvent)
    }

    saveFromTheEndOfTheForm(lastText = "You can delete it until it has an intake.", fieldAbove = "Starts")

    onNodeWithText("Ends (optional)").assertIsFocused().assertIsWhollyInView()
    onNodeWithText("Starts").assertIsWhollyInView()
  }

  private fun ComposeUiTest.showForm(fontScale: Float = 1f, content: @Composable () -> Unit) = setContent {
    CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale)) {
      ProvideScreenTitleFocus {
        TabsTheme { Box(Modifier.requiredSize(width = 400.dp, height = 560.dp)) { content() } }
      }
    }
  }

  private fun ComposeUiTest.saveFromTheEndOfTheForm(lastText: String, fieldAbove: String) {
    onNodeWithText(lastText).performScrollTo()
    onNodeWithText(fieldAbove).assertIsNotDisplayed()
    onNodeWithText("Save").performClick()
  }

  private fun SemanticsNodeInteraction.assertIsWhollyInView() {
    val node = fetchSemanticsNode()
    assertEquals(node.size.height.toFloat(), node.boundsInRoot.height)
  }

  private fun examplinEndingBeforeItStarts(): AddMedicationUiState {
    val examplin = Medication(name = "Examplin", strength = null, form = MedicationForm.Tablet, unit = "tablet")
    val scheduledTime = TimeEntryUiState(id = 0, time = LocalTime(9, 0), amountText = "1")
    return buildEditFormState(examplin, schedule = null, hasIntakes = false, today = today)
      .copy(times = listOf(scheduledTime), endDate = LocalDate(2026, 12, 22))
  }

  private fun onEvent(event: AddMedicationEvent) {
    form = when (event) {
      AddMedicationEvent.Save -> prepareFormSaveSubmission(form) { 1 }.nextState
      else -> form.after(event)
    }
  }
}
