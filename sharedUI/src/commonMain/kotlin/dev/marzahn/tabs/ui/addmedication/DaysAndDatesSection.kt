package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.formatShortDate
import dev.marzahn.tabs.ui.common.fullWeekdayRes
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
import dev.marzahn.tabs.ui.resources.add_medication_not_selected
import dev.marzahn.tabs.ui.resources.add_medication_section_dates
import dev.marzahn.tabs.ui.resources.add_medication_section_days
import dev.marzahn.tabs.ui.resources.add_medication_selected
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val DayToggleCheckedShape = RoundedCornerShape(14.dp)
private val DayToggleHeight = 44.dp
private val ConnectedButtonHeight = 44.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DaysSection(
  state: AddMedicationUiState,
  focusRegistry: AddMedicationFocusRegistry,
  onEvent: (AddMedicationEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val unselectedContainer = TabsTheme.colors.toggleContainer

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(spacing.medium),
  ) {
    Text(
      text = stringResource(Res.string.add_medication_section_days),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
    )

    DayPatternButtonGroup(
      selectedMode = state.dayPatternMode,
      unselectedContainer = unselectedContainer,
      onSelect = { onEvent(AddMedicationEvent.DayPatternSelected(it)) },
    )

    if (state.dayPatternMode == DayPatternMode.SomeDays) {
      WeekdayToggleRow(
        selectedWeekdays = state.selectedWeekdays,
        hasError = state.weekdaysError,
        unselectedContainer = unselectedContainer,
        focusRegistry = focusRegistry,
        onToggle = { onEvent(AddMedicationEvent.WeekdayToggled(it)) },
      )
    }

    if (state.dayPatternMode == DayPatternMode.EveryFewDays) {
      OutlinedTextField(
        value = state.intervalDaysText,
        onValueChange = { onEvent(AddMedicationEvent.IntervalDaysChanged(it)) },
        label = { Text(stringResource(Res.string.add_medication_interval_label)) },
        singleLine = true,
        isError = state.intervalDaysError,
        shape = MaterialTheme.shapes.extraSmall,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        trailingIcon = if (state.intervalDaysError) ({ FieldErrorIcon() }) else null,
        supportingText = if (state.intervalDaysError) {
          { Text(stringResource(Res.string.add_medication_error_interval)) }
        } else {
          null
        },
        modifier = Modifier
          .fillMaxWidth()
          .bringIntoViewRequester(
            focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.IntervalDays),
          )
          .focusRequester(focusRegistry.focusRequesterFor(FormErrorTarget.IntervalDays)),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DayPatternButtonGroup(
  selectedMode: DayPatternMode,
  unselectedContainer: Color,
  onSelect: (DayPatternMode) -> Unit,
) {
  val spacing = TabsTheme.spacing
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(spacing.hairline),
  ) {
    DayPatternMode.entries.forEachIndexed { index, mode ->
      val shapes = when (index) {
        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        DayPatternMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
      }
      ToggleButton(
        checked = selectedMode == mode,
        onCheckedChange = { onSelect(mode) },
        shapes = shapes,
        colors = ToggleButtonDefaults.toggleButtonColors(
          containerColor = unselectedContainer,
          contentColor = MaterialTheme.colorScheme.onSurface,
          checkedContainerColor = MaterialTheme.colorScheme.primary,
          checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(horizontal = spacing.small, vertical = spacing.small),
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .heightIn(min = ConnectedButtonHeight),
      ) {
        Text(
          text = stringResource(dayPatternLabelRes(mode)),
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WeekdayToggleRow(
  selectedWeekdays: Set<DayOfWeek>,
  hasError: Boolean,
  unselectedContainer: Color,
  focusRegistry: AddMedicationFocusRegistry,
  onToggle: (DayOfWeek) -> Unit,
) {
  val spacing = TabsTheme.spacing
  val selectedDesc = stringResource(Res.string.add_medication_selected)
  val notSelectedDesc = stringResource(Res.string.add_medication_not_selected)

  Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .bringIntoViewRequester(
          focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.Weekdays),
        )
        .focusRequester(focusRegistry.focusRequesterFor(FormErrorTarget.Weekdays)),
      horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
      WeekdaysMondayFirst.forEach { day ->
        val selected = day in selectedWeekdays
        val fullName = stringResource(weekdayFullNameRes(day))
        ToggleButton(
          checked = selected,
          onCheckedChange = { onToggle(day) },
          shapes = ToggleButtonDefaults.shapes(
            shape = CircleShape,
            checkedShape = DayToggleCheckedShape,
          ),
          colors = ToggleButtonDefaults.toggleButtonColors(
            containerColor = unselectedContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          ),
          contentPadding = PaddingValues(0.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = DayToggleHeight)
            .semantics {
              contentDescription = fullName
              stateDescription = if (selected) selectedDesc else notSelectedDesc
            },
        ) {
          Text(text = stringResource(weekdayShortLabelRes(day)))
        }
      }
    }

    if (hasError) {
      Text(
        text = stringResource(Res.string.add_medication_error_weekdays),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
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
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(spacing.medium),
  ) {
    Text(
      text = stringResource(Res.string.add_medication_section_dates),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
    )

    Column(verticalArrangement = Arrangement.spacedBy(spacing.extraSmall)) {
      DatesFieldsRow(
        state = state,
        focusRegistry = focusRegistry,
        onPickStartDate = onPickStartDate,
        onPickEndDate = onPickEndDate,
        onClearEndDate = onClearEndDate,
      )
      if (state.isStartDateLocked) {
        Text(
          text = stringResource(Res.string.edit_medication_start_locked_help),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      val endDateError = state.endDateError
      if (endDateError != null) {
        val errorRes = when (endDateError) {
          EndDateError.BeforeStartDate -> Res.string.add_medication_error_end_date
          EndDateError.BeforeToday -> Res.string.edit_medication_error_end_date_before_today
        }
        Text(
          text = stringResource(errorRes),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DatesFieldsRow(
  state: AddMedicationUiState,
  focusRegistry: AddMedicationFocusRegistry,
  onPickStartDate: () -> Unit,
  onPickEndDate: () -> Unit,
  onClearEndDate: () -> Unit,
) {
  val containerModifier = Modifier
    .fillMaxWidth()
    .bringIntoViewRequester(focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.EndDate))
  val spacing = Arrangement.spacedBy(TabsTheme.spacing.medium)
  val startField: @Composable (Modifier) -> Unit = { fieldModifier ->
    StartDateField(state, onPickStartDate, fieldModifier)
  }
  val endField: @Composable (Modifier) -> Unit = { fieldModifier ->
    EndDateField(
      state = state,
      onPick = onPickEndDate,
      onClear = onClearEndDate,
      modifier = fieldModifier.focusRequester(focusRegistry.focusRequesterFor(FormErrorTarget.EndDate)),
    )
  }
  if (LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD) {
    Column(modifier = containerModifier, verticalArrangement = spacing) {
      startField(Modifier)
      endField(Modifier)
    }
  } else {
    Row(modifier = containerModifier, horizontalArrangement = spacing) {
      startField(Modifier.weight(1f))
      endField(Modifier.weight(1f))
    }
  }
}

@Composable
private fun StartDateField(
  state: AddMedicationUiState,
  onPick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val label = stringResource(Res.string.add_medication_starts_label)
  val value = formatShortDate(state.startDate)
  if (state.isStartDateLocked) {
    LockedFormField(label = label, value = value, helpText = null, modifier = modifier)
  } else {
    DatePickerField(
      label = label,
      value = value,
      isError = false,
      onClick = onPick,
      onClear = null,
      modifier = modifier,
    )
  }
}

@Composable
private fun EndDateField(
  state: AddMedicationUiState,
  onPick: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  DatePickerField(
    label = stringResource(Res.string.add_medication_ends_label),
    value = state.endDate?.let { formatShortDate(it) }
      ?: stringResource(Res.string.add_medication_no_end_date),
    isError = state.endDateError != null,
    onClick = onPick,
    onClear = if (state.endDate != null) onClear else null,
    modifier = modifier,
  )
}

@Composable
private fun DatePickerField(
  label: String,
  value: String,
  isError: Boolean,
  onClick: () -> Unit,
  onClear: (() -> Unit)?,
  modifier: Modifier = Modifier,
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
  OutlinedTextField(
    value = value,
    onValueChange = {},
    readOnly = true,
    singleLine = true,
    isError = isError,
    shape = MaterialTheme.shapes.extraSmall,
    label = { Text(label) },
    interactionSource = interactionSource,
    trailingIcon = if (onClear != null) {
      {
        IconButton(onClick = onClear) {
          Icon(
            painter = painterResource(Res.drawable.ic_addmed_close),
            contentDescription = stringResource(Res.string.add_medication_clear_end_date),
          )
        }
      }
    } else {
      null
    },
    modifier = modifier
      .fillMaxWidth()
      .semantics {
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
