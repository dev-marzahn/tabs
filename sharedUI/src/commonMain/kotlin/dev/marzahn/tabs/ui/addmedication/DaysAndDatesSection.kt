package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.common.ConnectedToggleGroup
import dev.marzahn.tabs.ui.common.FormCard
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.ReadOnlyField
import dev.marzahn.tabs.ui.common.TabsIconButton
import dev.marzahn.tabs.ui.common.TabsIconButtonStyle
import dev.marzahn.tabs.ui.common.TypedField
import dev.marzahn.tabs.ui.common.formatShortDate
import dev.marzahn.tabs.ui.common.fullWeekdayRes
import dev.marzahn.tabs.ui.common.rememberLineWidths
import dev.marzahn.tabs.ui.common.staysInViewWhileFocused
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_clear_end_date
import dev.marzahn.tabs.ui.resources.add_medication_days_every_day
import dev.marzahn.tabs.ui.resources.add_medication_days_every_few_days
import dev.marzahn.tabs.ui.resources.add_medication_days_some_days
import dev.marzahn.tabs.ui.resources.add_medication_ends_label
import dev.marzahn.tabs.ui.resources.add_medication_error_end_date
import dev.marzahn.tabs.ui.resources.add_medication_error_interval
import dev.marzahn.tabs.ui.resources.add_medication_error_weekdays
import dev.marzahn.tabs.ui.resources.add_medication_interval_label
import dev.marzahn.tabs.ui.resources.add_medication_no_end_date
import dev.marzahn.tabs.ui.resources.add_medication_section_dates
import dev.marzahn.tabs.ui.resources.add_medication_section_days
import dev.marzahn.tabs.ui.resources.add_medication_starts_label
import dev.marzahn.tabs.ui.resources.edit_medication_error_end_date_before_today
import dev.marzahn.tabs.ui.resources.edit_medication_start_locked_help
import dev.marzahn.tabs.ui.resources.add_medication_weekday_fri_short
import dev.marzahn.tabs.ui.resources.add_medication_weekday_mon_short
import dev.marzahn.tabs.ui.resources.add_medication_weekday_sat_short
import dev.marzahn.tabs.ui.resources.add_medication_weekday_sun_short
import dev.marzahn.tabs.ui.resources.add_medication_weekday_thu_short
import dev.marzahn.tabs.ui.resources.add_medication_weekday_tue_short
import dev.marzahn.tabs.ui.resources.add_medication_weekday_wed_short
import dev.marzahn.tabs.ui.resources.ic_addmed_close
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val WIDE_YEAR = 2028
private const val WIDE_DAY = 28
private val PressKeys = setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.Spacebar)

@Composable
internal fun DaysSection(
  state: AddMedicationUiState,
  context: MedicationFormContext,
) = Column {
  FormSection(title = stringResource(Res.string.add_medication_section_days)) {
    ConnectedToggleGroup(
      options = DayPatternMode.entries,
      selected = state.dayPatternMode,
      label = { stringResource(dayPatternLabelRes(it)) },
      enabled = true,
      onSelect = { context.onEvent(AddMedicationEvent.DayPatternSelected(it)) },
    )
  }
  FormPart(shown = state.dayPatternMode.takeIf { it != DayPatternMode.EveryDay }) { mode ->
    val gapAbove = Modifier.padding(top = TabsTheme.spacing.medium)
    when (mode) {
      DayPatternMode.EveryDay -> Unit
      DayPatternMode.SomeDays -> WeekdayToggleRow(context, state, gapAbove)
      DayPatternMode.EveryFewDays -> IntervalCard(state, context, gapAbove)
    }
  }
}

@Composable
private fun IntervalCard(state: AddMedicationUiState, context: MedicationFormContext, modifier: Modifier = Modifier) =
  FormCard(modifier) {
    TypedField(
      value = state.intervalDaysText,
      onValueChange = { context.onEvent(AddMedicationEvent.IntervalDaysChanged(it)) },
      label = stringResource(Res.string.add_medication_interval_label),
      error = if (state.intervalDaysError) stringResource(Res.string.add_medication_error_interval) else null,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier = context.focusRegistry.focusFor(FormErrorTarget.IntervalDays).modifier,
    )
  }

@Composable
private fun WeekdayToggleRow(
  context: MedicationFormContext,
  state: AddMedicationUiState,
  modifier: Modifier = Modifier,
) {
  Column(modifier.staysInViewWhileFocused()) {
    Row(
      modifier = Modifier.fillMaxWidth().then(context.focusRegistry.focusFor(FormErrorTarget.Weekdays).modifier),
      horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small),
    ) {
      WeekdaysMondayFirst.forEach { day ->
        DayToggle(
          letter = stringResource(weekdayShortLabelRes(day)),
          dayName = stringResource(weekdayFullNameRes(day)),
          isSelected = day in state.selectedWeekdays,
          onToggle = { context.onEvent(AddMedicationEvent.WeekdayToggled(day)) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    FormPart(isShown = state.weekdaysError) {
      Text(
        text = stringResource(Res.string.add_medication_error_weekdays),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = TabsTheme.spacing.small),
      )
    }
  }
}

@Composable
internal fun DatesSection(
  state: AddMedicationUiState,
  focusRegistry: AddMedicationFocusRegistry,
  onPickStartDate: () -> Unit,
  onPickEndDate: () -> Unit,
  onClearEndDate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  FormSection(
    title = stringResource(Res.string.add_medication_section_dates),
    modifier = modifier,
  ) {
    val endDateFocus = focusRegistry.focusFor(FormErrorTarget.EndDate)
    FormCard {
      FieldPair(
        widestField = widestDateField(),
        gap = spacing.medium,
        first = { StartDateField(state, onPickStartDate) },
        second = { EndDateField(state, onPickEndDate, onClearEndDate, endDateFocus.cursorModifier) },
        modifier = endDateFocus.wholeFieldModifier,
      )
    }
  }
}

@Composable
private fun widestDateField(): Dp {
  val widths = rememberLineWidths()
  val typography = MaterialTheme.typography
  val labels = listOf(
    stringResource(Res.string.add_medication_starts_label),
    stringResource(Res.string.add_medication_ends_label),
  )
  val values = Month.entries.map { formatShortDate(LocalDate(WIDE_YEAR, it, WIDE_DAY)) } +
    stringResource(Res.string.add_medication_no_end_date)
  val text = maxOf(widths.widest(labels, typography.bodySmall), widths.widest(values, typography.bodyLarge))
  return fieldWidthAround(text) + fieldIconWidth()
}

@Composable
private fun StartDateField(state: AddMedicationUiState, onPick: () -> Unit) {
  val label = stringResource(Res.string.add_medication_starts_label)
  val value = formatShortDate(state.startDate)
  if (state.isStartDateLocked) {
    LockedFormField(label, value, helpText = stringResource(Res.string.edit_medication_start_locked_help))
  } else {
    PressableField(label, value, error = null, onPick)
  }
}

@Composable
private fun EndDateField(
  state: AddMedicationUiState,
  onPick: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  PressableField(
    label = stringResource(Res.string.add_medication_ends_label),
    value = state.endDate?.let { formatShortDate(it) }
      ?: stringResource(Res.string.add_medication_no_end_date),
    error = when (state.endDateError) {
      EndDateError.BeforeStartDate -> stringResource(Res.string.add_medication_error_end_date)
      EndDateError.BeforeToday -> stringResource(Res.string.edit_medication_error_end_date_before_today)
      null -> null
    },
    onClick = onPick,
    trailingIcon = if (state.endDate == null) null else {
      {
        TabsIconButton(
          icon = Res.drawable.ic_addmed_close,
          label = stringResource(Res.string.add_medication_clear_end_date),
          onClick = onClear,
          style = TabsIconButtonStyle.Plain,
        )
      }
    },
    modifier = modifier,
  )
}

@Composable
internal fun PressableField(
  label: String,
  value: String,
  error: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  textStyle: TextStyle = LocalTextStyle.current,
  trailingIcon: (@Composable () -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val currentOnClick by rememberUpdatedState(onClick)
  LaunchedEffect(interactionSource) {
    interactionSource.interactions.collect { interaction ->
      if (interaction is PressInteraction.Release) {
        currentOnClick()
      }
    }
  }
  ReadOnlyField(
    value = value,
    label = label,
    trailingIcon = trailingIcon,
    isError = error != null,
    supportingText = error,
    textStyle = textStyle,
    interactionSource = interactionSource,
    modifier = modifier.onKeyEvent { event ->
      val isPress = event.type == KeyEventType.KeyDown && event.key in PressKeys
      if (isPress) currentOnClick()
      isPress
    }.semantics {
      role = Role.Button
      onClick {
        currentOnClick()
        true
      }
    },
  )
}

private fun dayPatternLabelRes(mode: DayPatternMode): StringResource = when (mode) {
  DayPatternMode.EveryDay -> Res.string.add_medication_days_every_day
  DayPatternMode.SomeDays -> Res.string.add_medication_days_some_days
  DayPatternMode.EveryFewDays -> Res.string.add_medication_days_every_few_days
}

private fun weekdayShortLabelRes(day: DayOfWeek): StringResource = when (day) {
  DayOfWeek.MONDAY -> Res.string.add_medication_weekday_mon_short
  DayOfWeek.TUESDAY -> Res.string.add_medication_weekday_tue_short
  DayOfWeek.WEDNESDAY -> Res.string.add_medication_weekday_wed_short
  DayOfWeek.THURSDAY -> Res.string.add_medication_weekday_thu_short
  DayOfWeek.FRIDAY -> Res.string.add_medication_weekday_fri_short
  DayOfWeek.SATURDAY -> Res.string.add_medication_weekday_sat_short
  DayOfWeek.SUNDAY -> Res.string.add_medication_weekday_sun_short
}

private fun weekdayFullNameRes(day: DayOfWeek): StringResource = fullWeekdayRes(day)
