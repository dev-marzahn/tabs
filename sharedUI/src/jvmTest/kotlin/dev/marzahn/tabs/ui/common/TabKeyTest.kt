package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.input.ImeAction
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.addmedication.AddMedicationFocusRegistry
import dev.marzahn.tabs.ui.addmedication.AddMedicationUiState
import dev.marzahn.tabs.ui.addmedication.MedicationFormEvent
import dev.marzahn.tabs.ui.addmedication.MedicationSection
import dev.marzahn.tabs.ui.addmedication.reduceMedicationFormEvent
import dev.marzahn.tabs.ui.backup.PasswordField
import dev.marzahn.tabs.ui.backup.PasswordFieldLabels
import dev.marzahn.tabs.ui.dose.DoseAnswerItem
import dev.marzahn.tabs.ui.dose.DoseItemAnswer
import dev.marzahn.tabs.ui.dose.EditAmountDialog
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TabKeyTest {
  @Test
  fun tabGoesThroughTheMedicationFormAndShiftTabGoesBack() = runComposeUiTest {
    var form by mutableStateOf(AddMedicationUiState(initialStartDate = LocalDate(2026, 12, 23)))
    setContent {
      TabsTheme {
        MedicationSection(
          state = form,
          focusRegistry = AddMedicationFocusRegistry(),
          onEvent = { form = reduceMedicationFormEvent(form, it as MedicationFormEvent) },
        )
      }
    }
    onNodeWithText("Name").performTextInput("Examplin")

    assertTabGoesThroughAndShiftTabGoesBack(
      onNodeWithText("Name"),
      onNodeWithText("Strength (optional)"),
      onNodeWithText("Form"),
      onNodeWithText("Unit"),
    )

    assertEquals("Examplin", form.name)
  }

  @Test
  fun tabLeavesAPasswordFieldAndShiftTabGoesBack() = runComposeUiTest {
    var password by mutableStateOf("")
    setContent {
      TabsTheme {
        PasswordField(
          initialPassword = "",
          onPasswordChange = { password = it },
          labels = PasswordFieldLabels.Password,
          enabled = true,
          imeAction = ImeAction.Done,
          onImeAction = {},
        )
      }
    }
    onNode(hasSetTextAction()).performTextInput("samplex12")

    assertTabGoesThroughAndShiftTabGoesBack(
      onNode(hasSetTextAction()),
      onNodeWithContentDescription("Show password"),
    )

    assertEquals("samplex12", password)
  }

  @Test
  fun tabLeavesTheFieldOfADialogAndShiftTabGoesBack() = runComposeUiTest {
    val amount = Amount.parse("2")
    val dose = DoseAnswerItem(
      doseRef = DoseRef(scheduleId = 1, scheduledAt = LocalDateTime(2026, 12, 23, 9, 0)),
      medicationId = 1,
      medicationTitle = "Examplin",
      form = MedicationForm.Tablet,
      unit = "tablet",
      scheduledAmount = amount,
      effectiveAmount = amount,
      answer = DoseItemAnswer.Unanswered,
      isExpanded = false,
    )
    setContent {
      TabsTheme { EditAmountDialog(dose, onConfirm = {}, onDismiss = {}) }
    }

    assertTabGoesThroughAndShiftTabGoesBack(onNode(hasSetTextAction()), onNode(hasText("¼")))

    onNode(hasSetTextAction()).assertTextContains("2")
  }

  private fun ComposeUiTest.assertTabGoesThroughAndShiftTabGoesBack(vararg controls: SemanticsNodeInteraction) {
    controls.first().requestFocus()
    controls.drop(1).forEach { next ->
      onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
      next.assertIsFocused()
    }
    controls.reversed().drop(1).forEach { previous ->
      onNode(isFocused()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
      previous.assertIsFocused()
    }
  }
}
