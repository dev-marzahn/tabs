package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.ui.addmedication.AddMedicationFocusRegistry
import dev.marzahn.tabs.ui.addmedication.AddMedicationUiState
import dev.marzahn.tabs.ui.addmedication.FormSnapshot
import dev.marzahn.tabs.ui.addmedication.MedicationFormContext
import dev.marzahn.tabs.ui.addmedication.MedicationFormMode
import dev.marzahn.tabs.ui.addmedication.ScheduleSection
import dev.marzahn.tabs.ui.addmedication.UnitStopsStockCard
import dev.marzahn.tabs.ui.home.DoseRow
import dev.marzahn.tabs.ui.home.HomeDoseItem
import dev.marzahn.tabs.ui.medications.ActiveMedicationItem
import dev.marzahn.tabs.ui.medications.ActiveMedicationSchedule
import dev.marzahn.tabs.ui.medications.formatScheduleSummary
import dev.marzahn.tabs.ui.stock.formatStockLeft
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.time.Instant

private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
private val dueInstant = Instant.parse("2026-12-15T08:00:00Z")
private val twoAndAHalf = Amount.parse("2.5")
private val typedSprays = Medication(name = "Samplex", form = MedicationForm.Other, unit = "Sprays")

@OptIn(ExperimentalTestApi::class)
class AmountsOnEveryScreenTest {
  @Test
  fun aTypedUnitReadsTheSameOnEveryScreenOfAJapanesePhone() = runComposeUiTestOnAPhoneSetTo(Locale.JAPAN) {
    setContent {
      TabsTheme {
        Column {
          TodayRow()
          Text(formatScheduleSummary(scheduledSprays, is24Hour = true))
          Text(formatStockLeft(StockLevel.Left(StockQuantity.of(twoAndAHalf)), typedSprays.unit))
          UnitStopsStockCard(savedUnit = typedSprays.unit, typedUnit = "ml")
          ClearedAmounts()
        }
      }
    }

    listOf(
      "2½ sprays",
      "2½ sprays at 08:00 · every day",
      "2½ sprays left",
      "Saving the new unit stops this medication's stock, because it was counted in sprays, " +
        "and deletes its low stock warning. You can enter a new count after saving.",
      "The unit changed, so each amount was cleared. Enter them again in tablets.",
    ).forEach { onNodeWithText(it, useUnmergedTree = true).assertExists() }
  }
}

@Composable
private fun TodayRow() = DoseRow(
  item = HomeDoseItem(
    dose = Dose(
      medication = typedSprays,
      scheduleId = 1,
      scheduledAt = dueAt,
      fireAt = dueInstant,
      amount = twoAndAHalf,
      missedAt = dueInstant,
    ),
    state = DoseDisplayState.Due,
    isYesterday = false,
  ),
  shape = RectangleShape,
  is24Hour = true,
  onClick = {},
)

private val scheduledSprays = ActiveMedicationItem(
  medication = typedSprays,
  schedule = ActiveMedicationSchedule.Scheduled(
    Schedule(
      medicationId = 1,
      times = listOf(ScheduleTime(dueAt.time, twoAndAHalf)),
      dayPattern = DayPattern.Daily,
      startDate = dueAt.date,
      effectiveFrom = dueInstant,
    ),
  ),
  stockLevel = null,
  isStockLow = false,
)

@Composable
private fun ClearedAmounts() = ScheduleSection(
  state = AddMedicationUiState(
    mode = MedicationFormMode.Edit(
      savedMedication = typedSprays,
      savedSchedule = null,
      baseline = FormSnapshot.blank(dueAt.date),
      hasIntakes = false,
      unitChangedClearedAmounts = true,
    ),
    unit = "Tablet",
    times = emptyList(),
    initialStartDate = dueAt.date,
  ),
  context = MedicationFormContext(
    is24Hour = true,
    focusRegistry = AddMedicationFocusRegistry(),
    onOpenPicker = {},
    onEvent = {},
  ),
  onPickTime = {},
)
