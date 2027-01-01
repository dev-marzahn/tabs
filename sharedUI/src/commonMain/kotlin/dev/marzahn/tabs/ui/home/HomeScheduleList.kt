package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.UnscheduledRow
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.screenContentPadding
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.common.stableKey
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_log_another_body
import dev.marzahn.tabs.ui.resources.home_log_another_title
import dev.marzahn.tabs.ui.resources.home_log_as_needed
import dev.marzahn.tabs.ui.resources.home_no_doses_today
import dev.marzahn.tabs.ui.resources.home_section_log
import dev.marzahn.tabs.ui.resources.home_section_next
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Suppress("LongParameterList")
@Composable
internal fun ScheduleLayout(
  today: LocalDate,
  notices: TodayNotices,
  body: HomeBody.Schedule,
  listState: LazyListState,
  is24Hour: Boolean,
  listNavigation: TodayListNavigation,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  onDoseClick: (HomeDoseItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val lowStockRows = lowStockRows(body.lowStocks)
  val isAnyLow = body.lowStocks.isNotEmpty()
  val firstItemBelowCardsModifier = if (isAnyLow) Modifier else notices.firstItemBelowModifier
  LazyColumn(
    state = listState,
    modifier = modifier,
    contentPadding = screenContentPadding(bottom = sizes.fabBottomClearance),
  ) {
    if (notices.anyVisible) {
      item(key = "notices") {
        Spacer(modifier = Modifier.height(spacing.large))
        NoticesColumn(
          notices = notices,
          onTurnOnNotifications = onTurnOnNotifications,
          onAllowExactAlarms = onAllowExactAlarms,
        )
      }
    }
    if (isAnyLow) lowStockItem(lowStockRows, notices, listNavigation.onAddRefill)
    if (body.showNoDosesToday) {
      item(key = "no-doses-today") {
        Text(
          text = stringResource(Res.string.home_no_doses_today),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = firstItemBelowCardsModifier.padding(top = spacing.extraLarge),
        )
      }
    }
    doseGroupItems(
      groups = body.groups,
      firstHeaderModifier = if (body.showNoDosesToday) Modifier else firstItemBelowCardsModifier,
      is24Hour = is24Hour,
      onDoseClick = onDoseClick,
      onIntakeClick = listNavigation.onEditIntake,
    )
    logIntakeItems(
      asNeededMedications = body.asNeededMedications,
      onLogIntake = listNavigation.onLogIntake,
    )
    if (body.nextMedications.isNotEmpty()) {
      nextMedicationItems(
        nextMedications = body.nextMedications,
        today = today,
        is24Hour = is24Hour,
      )
    }
  }
}

private fun LazyListScope.lowStockItem(
  rows: LowStockRows,
  noticesAbove: TodayNotices,
  onAddRefill: (medicationId: Long) -> Unit,
) = item(key = "low-stock") {
  Spacer(Modifier.height(with(TabsTheme.spacing) { if (noticesAbove.anyVisible) medium else large }))
  LowStockCard(rows, onAddRefill, titleModifier = noticesAbove.firstItemBelowModifier)
}

private fun LazyListScope.doseGroupItems(
  groups: List<HomeDoseGroup>,
  firstHeaderModifier: Modifier,
  is24Hour: Boolean,
  onDoseClick: (HomeDoseItem) -> Unit,
  onIntakeClick: (Long) -> Unit,
) {
  groups.forEachIndexed { groupIndex, group ->
    item(key = "group-header:${group.key}") {
      DoseGroupHeader(
        group = group,
        is24Hour = is24Hour,
        modifier = if (groupIndex == 0) firstHeaderModifier else Modifier,
      )
    }
    itemsIndexed(
      items = group.doses,
      key = { _, item -> "dose:${group.key}:${item.dose.ref.stableKey}" },
    ) { index, item ->
      SegmentGap(index)
      DoseRow(
        item = item,
        shape = segmentedItemShape(index, group.rowCount),
        is24Hour = is24Hour,
        onClick = onDoseClick,
      )
    }
    itemsIndexed(
      items = group.unscheduledIntakes,
      key = { _, item -> "intake:${item.intake.id}" },
    ) { intakeIndex, item ->
      val index = group.doses.size + intakeIndex
      SegmentGap(index)
      UnscheduledRow(
        medication = item.medication,
        amount = item.intake.amount,
        takenAt = item.takenAt,
        shape = segmentedItemShape(index, group.rowCount),
        is24Hour = is24Hour,
        showArchived = false,
        interaction = RowInteraction.Click { onIntakeClick(item.intake.id) },
      )
    }
  }
}

private fun LazyListScope.logIntakeItems(
  asNeededMedications: List<Medication>,
  onLogIntake: (Long?) -> Unit,
) {
  val rowCount = asNeededMedications.size + 1
  item(key = "log-header") {
    SectionHeader(text = stringResource(Res.string.home_section_log))
  }
  itemsIndexed(
    items = asNeededMedications,
    key = { _, medication -> "log:${medication.id}" },
  ) { index, medication ->
    SegmentGap(index)
    LogIntakeRow(
      label = medication.displayLabel(),
      subtitle = stringResource(Res.string.home_log_as_needed),
      shape = segmentedItemShape(index, rowCount),
      onClick = { onLogIntake(medication.id) },
    )
  }
  item(key = "log:another") {
    SegmentGap(asNeededMedications.size)
    LogIntakeRow(
      label = stringResource(Res.string.home_log_another_title),
      subtitle = stringResource(Res.string.home_log_another_body),
      shape = segmentedItemShape(asNeededMedications.size, rowCount),
      onClick = { onLogIntake(null) },
    )
  }
}

private fun LazyListScope.nextMedicationItems(
  nextMedications: List<NextMedicationDose>,
  today: LocalDate,
  is24Hour: Boolean,
) {
  item(key = "next-header") {
    SectionHeader(text = stringResource(Res.string.home_section_next))
  }
  itemsIndexed(
    items = nextMedications,
    key = { _, item -> "next:${item.medication.id}" },
  ) { index, item ->
    SegmentGap(index)
    NextDoseRow(
      item = item,
      today = today,
      shape = segmentedItemShape(index, nextMedications.size),
      is24Hour = is24Hour,
    )
  }
}

@Composable
private fun SegmentGap(index: Int) {
  if (index > 0) {
    Spacer(modifier = Modifier.height(TabsTheme.spacing.hairline))
  }
}

@Composable
private fun SectionHeader(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = TabsTheme.spacing.extraLarge, bottom = TabsTheme.spacing.small),
  )
}
