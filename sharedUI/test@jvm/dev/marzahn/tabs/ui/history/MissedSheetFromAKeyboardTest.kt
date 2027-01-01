package dev.marzahn.tabs.ui.history

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test

private val doseDay = LocalDate(2026, 12, 14)
private val dueAt = LocalDateTime(doseDay, LocalTime(8, 0))
private val missedExamplin = MissedDoseSheetState.MarkTaken(
  dose = Dose(
    medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
    scheduleId = 1,
    scheduledAt = dueAt,
    fireAt = dueAt.toInstant(TimeZone.UTC),
    amount = Amount.parse("1"),
    missedAt = LocalDateTime(2026, 12, 15, 0, 0).toInstant(TimeZone.UTC),
  ),
  doseDate = doseDay,
  isToday = false,
  selectedDate = doseDay,
  selectedTime = LocalTime(8, 0),
  isNow = false,
  isLaterThanNow = false,
)

@OptIn(ExperimentalTestApi::class)
class MissedSheetFromAKeyboardTest {
  @Test
  fun enterOnTheDateOpensItsPicker() = runWithMissedSheet {
    pressOnField("Date", Key.Enter)

    onNodeWithText("OK").assertExists()
  }

  @Test
  fun theSpaceBarOnTheTimeOpensItsPicker() = runWithMissedSheet {
    pressOnField("Time", Key.Spacebar)

    onNodeWithText("OK").assertExists()
  }

  private fun ComposeUiTest.pressOnField(label: String, key: Key) {
    onNodeWithText("OK").assertDoesNotExist()
    onNodeWithText(label).requestFocus().assertIsFocused().performKeyInput { pressKey(key) }
  }

  private fun runWithMissedSheet(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
    lateinit var input: InputModeManager
    setContent {
      input = LocalInputModeManager.current
      TabsTheme {
        HistoryMissedSheet(
          sheet = missedExamplin,
          today = LocalDate(2026, 12, 15),
          is24Hour = true,
          actions = MissedSheetActions({}, {}, {}, {}, {}),
        )
      }
    }
    runOnIdle { input.requestInputMode(InputMode.Keyboard) }
    test()
  }
}
