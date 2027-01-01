package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.BadgeTone
import dev.marzahn.tabs.ui.common.EmptyState
import dev.marzahn.tabs.ui.common.HeroBadge
import dev.marzahn.tabs.ui.common.MovingItem
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.SegmentGap
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.TabsDatePickerDialog
import dev.marzahn.tabs.ui.common.TabsIconButton
import dev.marzahn.tabs.ui.common.TabsIconButtonStyle
import dev.marzahn.tabs.ui.common.TimeGroupHeader
import dev.marzahn.tabs.ui.common.UnscheduledRow
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.movingItem
import dev.marzahn.tabs.ui.common.movingItems
import dev.marzahn.tabs.ui.common.rememberLineWidths
import dev.marzahn.tabs.ui.common.safeContentWidth
import dev.marzahn.tabs.ui.common.screenContentPadding
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_day_today
import dev.marzahn.tabs.ui.resources.history_day_yesterday
import dev.marzahn.tabs.ui.resources.history_empty_day_body
import dev.marzahn.tabs.ui.resources.history_empty_day_title
import dev.marzahn.tabs.ui.resources.history_group_due_pill
import dev.marzahn.tabs.ui.resources.history_next_day
import dev.marzahn.tabs.ui.resources.history_pick_date
import dev.marzahn.tabs.ui.resources.history_previous_day
import dev.marzahn.tabs.ui.resources.ic_chevron_right
import dev.marzahn.tabs.ui.resources.ic_history_calendar_today
import dev.marzahn.tabs.ui.resources.ic_history_chevron_left
import dev.marzahn.tabs.ui.resources.ic_history_event_note
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val DAY_BAR_MIN_HEIGHT = 56.dp
private val CALENDAR_ICON_SIZE = 20.dp

@Composable
internal fun HistoryDayTab(
  state: HistoryUiState.Content,
  is24Hour: Boolean,
  actions: HistoryScreenActions,
  bar: NestedScrollConnection,
  barColor: () -> Color,
) {
  var isPickingDate by retain { mutableStateOf(false) }

  Column(Modifier.fillMaxSize()) {
    DayNavigationBar(state, actions, onPickDate = { isPickingDate = true }, Modifier.partOfBar(barColor))
    MovingPages(state, HistoryUiState.Content::selectedDate, bar) { shown, barOfPage ->
      DayPage(
        DayRows(shown, is24Hour, actions.onOpenMissedSheet),
        Modifier.fillMaxSize().nestedScroll(barOfPage),
      )
    }
  }

  if (isPickingDate) {
    TabsDatePickerDialog(
      initialDate = state.selectedDate,
      minDate = state.minDate,
      maxDate = state.today,
      onDismiss = { isPickingDate = false },
      onConfirm = { picked ->
        isPickingDate = false
        actions.onSelectDate(picked)
      },
    )
  }
}

@Composable
private fun DayNavigationBar(
  state: HistoryUiState.Content,
  actions: HistoryScreenActions,
  onPickDate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .safeContentWidth()
      .padding(top = TabsTheme.spacing.small)
      .heightIn(min = DAY_BAR_MIN_HEIGHT)
      .padding(horizontal = TabsTheme.spacing.screenMargin),
  ) {
    TabsIconButton(
      icon = Res.drawable.ic_history_chevron_left,
      label = stringResource(Res.string.history_previous_day),
      onClick = actions.onPreviousDay,
      style = TabsIconButtonStyle.Tonal,
      enabled = state.canGoPrevious,
    )
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
      DayButton(dayText(state.selectedDate, state.today), onPickDate)
    }
    TabsIconButton(
      icon = Res.drawable.ic_chevron_right,
      label = stringResource(Res.string.history_next_day),
      onClick = actions.onNextDay,
      style = TabsIconButtonStyle.Tonal,
      enabled = state.canGoNext,
    )
  }
}

@Composable
private fun dayText(date: LocalDate, today: LocalDate): String = when (val label = classifyHistoryDay(date, today)) {
  HistoryDayLabel.Today -> stringResource(Res.string.history_day_today)
  HistoryDayLabel.Yesterday -> stringResource(Res.string.history_day_yesterday)
  is HistoryDayLabel.Formatted -> label.text
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DayButton(day: String, onClick: () -> Unit) {
  val spacing = TabsTheme.spacing
  val style = MaterialTheme.typography.titleLargeEmphasized
  val description = "$day, ${stringResource(Res.string.history_pick_date)}"
  TabsButton(
    onClick = onClick,
    style = TabsButtonStyle.Text,
    modifier = Modifier.semantics { contentDescription = description },
  ) {
    BoxWithConstraints(Modifier.weight(1f, fill = false)) {
      val isOnOneLineWithIcon =
        rememberLineWidths().of(day, style) + spacing.small + CALENDAR_ICON_SIZE <= maxWidth
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(day, color = MaterialTheme.colorScheme.onSurface, style = style, textAlign = TextAlign.Center)
        if (isOnOneLineWithIcon) {
          Icon(
            painterResource(Res.drawable.ic_history_calendar_today),
            contentDescription = null,
            Modifier.padding(start = spacing.small).size(CALENDAR_ICON_SIZE),
            MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

private class DayRows(
  val day: HistoryUiState.Content,
  val is24Hour: Boolean,
  val onOpenMissedSheet: (HistoryEntry.ScheduledDose) -> Unit,
)

@Composable
private fun DayPage(rows: DayRows, modifier: Modifier = Modifier) {
  val groups = rows.day.dayGroups
  if (groups.isEmpty()) {
    HistoryEmptyState(
      title = stringResource(Res.string.history_empty_day_title),
      body = stringResource(Res.string.history_empty_day_body),
      modifier = modifier,
    )
    return
  }
  val items = buildList {
    groups.forEachIndexed { index, group -> dayGroupItems(group, isFirst = index == 0, rows) }
  }
  LazyColumn(
    modifier = modifier.safeContentWidth(),
    contentPadding = screenContentPadding(bottom = TabsTheme.spacing.extraExtraLarge),
  ) {
    movingItems(items)
  }
}

private fun MutableList<MovingItem>.dayGroupItems(group: HistoryTimeGroup, isFirst: Boolean, rows: DayRows) {
  movingItem(key = group.key) {
    TimeGroupHeader(
      title = formatClockTime(group.time, rows.is24Hour),
      hasDueDose = group.hasDueDose,
      duePillText = stringResource(Res.string.history_group_due_pill),
      gapAbove = if (isFirst) TabsTheme.spacing.small else TabsTheme.spacing.extraExtraLarge,
    )
  }
  group.entries.forEachIndexed { index, entry ->
    movingItem(key = entry.key) {
      val shape = segmentedItemShape(index, group.entries.size)
      SegmentGap(index)
      when (entry) {
        is HistoryEntry.ScheduledDose -> HistoryDoseRow(
          entry = entry,
          doseDate = rows.day.selectedDate,
          today = rows.day.today,
          shape = shape,
          is24Hour = rows.is24Hour,
          interaction = if (entry.canOpenSheet) {
            RowInteraction.Click { rows.onOpenMissedSheet(entry) }
          } else {
            RowInteraction.None
          },
        )
        is HistoryEntry.Unscheduled -> UnscheduledRow(
          medication = entry.medication,
          amount = entry.amount,
          takenAt = entry.takenAt,
          shape = shape,
          is24Hour = rows.is24Hour,
          showArchived = true,
          interaction = RowInteraction.None,
        )
      }
    }
  }
}

@Composable
internal fun HistoryEmptyState(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
) {
  EmptyState(title, body, modifier.safeContentWidth()) {
    HeroBadge(Res.drawable.ic_history_event_note, CircleShape, BadgeTone.Neutral)
  }
}
