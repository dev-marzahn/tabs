package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.DoseDisplayState
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

private val today = LocalDate(2026, 12, 23)
private val dueAt = LocalDateTime(2026, 12, 23, 8, 0)
private val examplin = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet")
private val examplinAtEight = Dose(
  medication = examplin,
  scheduleId = 1,
  scheduledAt = dueAt,
  fireAt = dueAt.toInstant(TimeZone.UTC),
  amount = Amount.parse("1"),
  missedAt = LocalDateTime(2026, 12, 24, 0, 0).toInstant(TimeZone.UTC),
)

private val sixOClock = LocalDateTime(2026, 12, 23, 6, 0)
private val samplinAtSix = examplinAtEight.copy(
  medication = Medication(id = 2, name = "Samplin", form = MedicationForm.Tablet, unit = "tablet"),
  scheduleId = 2,
  scheduledAt = sixOClock,
  fireAt = sixOClock.toInstant(TimeZone.UTC),
)

internal val examplinUsedUp = LowStock(examplin, LowStockReason.UsedUp(StockLevel.NoneLeft))

internal val samplinSkippedAtSix = HomeDoseGroup(
  key = "early",
  dueAt = sixOClock,
  isYesterday = false,
  hasDueDose = false,
  doses = listOf(HomeDoseItem(samplinAtSix, DoseDisplayState.Skipped, isYesterday = false)),
)

internal fun todayWithExamplin(
  doseState: DoseDisplayState,
  isSheetOpen: Boolean,
  lowStocks: List<LowStock> = emptyList(),
  notices: HomeNotices = HomeNotices(),
  earlierGroups: List<HomeDoseGroup> = emptyList(),
): HomeUiState.Content {
  val item = HomeDoseItem(examplinAtEight, doseState, isYesterday = false)
  val morning = HomeDoseGroup(
    key = "morning",
    dueAt = dueAt,
    isYesterday = false,
    hasDueDose = doseState == DoseDisplayState.Due,
    doses = listOf(item),
  )
  return HomeUiState.Content(
    today = today,
    notices = notices,
    body = HomeBody.Schedule(
      groups = earlierGroups + morning,
      asNeededMedications = emptyList(),
      nextMedications = emptyList(),
      showNoDosesToday = false,
      lowStocks = lowStocks,
    ),
    doseSheet = if (isSheetOpen) sheetOf(item) else null,
  )
}

private fun sheetOf(item: HomeDoseItem) = DoseSheetState(
  item = item,
  selectedDate = today,
  selectedTakenAt = LocalTime(8, 12),
  isNow = true,
  isLaterThanNow = false,
  canPickYesterday = false,
  yesterdayDate = LocalDate(2026, 12, 22),
  todayDate = today,
  snooze = null,
)
