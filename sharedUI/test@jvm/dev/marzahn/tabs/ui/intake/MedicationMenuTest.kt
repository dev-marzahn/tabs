package dev.marzahn.tabs.ui.intake

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.FieldFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MedicationMenuTest {
  @Test
  fun pickingAMedicationFillsTheFieldAndClosesTheMenu() = runComposeUiTest {
    val samplex = Medication(id = 1, name = "Samplex", form = MedicationForm.Tablet, unit = "tablet")
    val examplin = Medication(id = 2, name = "Examplin", form = MedicationForm.Tablet, unit = "tablet")
    var draft by mutableStateOf(IntakeDraft(medication = null))
    setContent {
      TabsTheme {
        MedicationSection(
          state = formWith(listOf(samplex, examplin), draft),
          focus = remember { FieldFocus() },
          onSelect = { draft = draft.copy(medication = it) },
        )
      }
    }

    onNodeWithText("Choose a medication").performClick()
    onNodeWithText("Examplin").performClick()

    assertEquals(examplin, draft.medication)
    onNodeWithText("Examplin").assertExists()
    onNodeWithText("Samplex").assertDoesNotExist()
  }

  private fun formWith(choices: List<Medication>, draft: IntakeDraft) = IntakeUiState.Form(
    saved = null,
    choices = choices,
    showChoicesHelp = false,
    draft = draft,
    time = IntakeTimeField(LocalTime(9, 2), isNow = true, isLaterThanNow = false, isSkipped = false),
    errors = IntakeFormErrors(),
    isSaving = false,
    interceptsSystemBack = false,
    dialog = null,
  )
}
