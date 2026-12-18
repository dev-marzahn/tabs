package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.TabsDatePickerDialog
import dev.marzahn.tabs.ui.common.TimeGroupHeader
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_day_today
import dev.marzahn.tabs.ui.resources.history_day_yesterday
import dev.marzahn.tabs.ui.resources.history_empty_day_body
import dev.marzahn.tabs.ui.resources.history_empty_day_title
import dev.marzahn.tabs.ui.resources.history_group_due_pill
import dev.marzahn.tabs.ui.resources.history_next_day
import dev.marzahn.tabs.ui.resources.history_pick_date
import dev.marzahn.tabs.ui.resources.history_picker_cancel
import dev.marzahn.tabs.ui.resources.history_picker_ok
import dev.marzahn.tabs.ui.resources.history_previous_day
import dev.marzahn.tabs.ui.resources.ic_history_calendar_today
import dev.marzahn.tabs.ui.resources.ic_history_chevron_left
import dev.marzahn.tabs.ui.resources.ic_history_chevron_right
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
  onPreviousDay: () -> Unit,
  onNextDay: () -> Unit,
  onSelectDate: (LocalDate) -> Unit,
  onOpenMissedSheet: (HistoryEntry.ScheduledDose) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showDatePicker by remember { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxSize()) {
    DayNavigationBar(
      selectedDate = state.selectedDate,
      today = state.today,
      canGoPrevious = state.canGoPrevious,
      canGoNext = state.canGoNext,
      onPreviousDay = onPreviousDay,
      onNextDay = onNextDay,
      onPickDate = { showDatePicker = true },
    )
    if (state.dayGroups.isEmpty()) {
      HistoryEmptyState(
        title = stringResource(Res.string.history_empty_day_title),
        body = stringResource(Res.string.history_empty_day_body),
        modifier = Modifier.weight(1f),
      )
    } else {
      DayGroupsList(
        groups = state.dayGroups,
        doseDate = state.selectedDate,
        today = state.today,
        is24Hour = is24Hour,
        onOpenMissedSheet = onOpenMissedSheet,
        modifier = Modifier.weight(1f),
      )
    }
  }

  if (showDatePicker) {
    TabsDatePickerDialog(
      initialDate = state.selectedDate,
      confirmLabel = stringResource(Res.string.history_picker_ok),
      cancelLabel = stringResource(Res.string.history_picker_cancel),
      minDate = state.minDate,
      maxDate = state.today,
      onDismiss = { showDatePicker = false },
      onConfirm = { picked ->
        showDatePicker = false
        onSelectDate(picked)
      },
    )
  }
}

@Composable
private fun DayNavigationBar(
  selectedDate: LocalDate,
  today: LocalDate,
  canGoPrevious: Boolean,
  canGoNext: Boolean,
  onPreviousDay: () -> Unit,
  onNextDay: () -> Unit,
  onPickDate: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val dayText = when (val label = classifyHistoryDay(selectedDate, today)) {
    HistoryDayLabel.Today -> stringResource(Res.string.history_day_today)
    HistoryDayLabel.Yesterday -> stringResource(Res.string.history_day_yesterday)
    is HistoryDayLabel.Formatted -> label.text
  }
  val pickDateDescription = stringResource(Res.string.history_pick_date)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = DAY_BAR_MIN_HEIGHT)
      .padding(horizontal = spacing.small),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = onPreviousDay,
      enabled = canGoPrevious,
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_history_chevron_left),
        contentDescription = stringResource(Res.string.history_previous_day),
      )
    }
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.Center,
    ) {
      TextButton(
        onClick = onPickDate,
        modifier = Modifier.semantics { contentDescription = "$dayText, $pickDateDescription" },
      ) {
        Text(
          text = dayText,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(spacing.small))
        Icon(
          painter = painterResource(Res.drawable.ic_history_calendar_today),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(CALENDAR_ICON_SIZE),
        )
      }
    }
    IconButton(
      onClick = onNextDay,
      enabled = canGoNext,
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_history_chevron_right),
        contentDescription = stringResource(Res.string.history_next_day),
      )
    }
  }
}

@Composable
private fun DayGroupsList(
  groups: List<HistoryTimeGroup>,
  doseDate: LocalDate,
  today: LocalDate,
  is24Hour: Boolean,
  onOpenMissedSheet: (HistoryEntry.ScheduledDose) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  LazyColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(
      start = spacing.screenMargin,
      end = spacing.screenMargin,
      bottom = spacing.extraExtraLarge,
    ),
  ) {
    for (group in groups) {
      item(key = group.key) {
        TimeGroupHeader(
          title = formatClockTime(group.time, is24Hour),
          hasDueDose = group.hasDueDose,
          duePillText = stringResource(Res.string.history_group_due_pill),
        )
      }
      itemsIndexed(
        items = group.entries,
        key = { _, entry -> entry.key },
      ) { index, entry ->
        val shape = segmentedItemShape(index = index, count = group.entries.size)
        val rowModifier = if (index < group.entries.lastIndex) {
          Modifier.padding(bottom = spacing.hairline)
        } else {
          Modifier
        }
        when (entry) {
          is HistoryEntry.ScheduledDose -> HistoryDoseRow(
            entry = entry,
            doseDate = doseDate,
            today = today,
            shape = shape,
            is24Hour = is24Hour,
            onClick = { onOpenMissedSheet(entry) },
            modifier = rowModifier,
          )
          is HistoryEntry.Unscheduled -> HistoryUnscheduledRow(
            entry = entry,
            shape = shape,
            is24Hour = is24Hour,
            modifier = rowModifier,
          )
        }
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
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Box(
    modifier = modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = spacing.extraExtraLarge, vertical = spacing.extraExtraLarge),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        modifier = Modifier
          .size(sizes.heroBadge)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_history_event_note),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(sizes.heroIcon),
        )
      }
      Spacer(modifier = Modifier.height(spacing.extraExtraLarge))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(spacing.small))
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = sizes.emptyBodyMaxWidth),
      )
    }
  }
}
