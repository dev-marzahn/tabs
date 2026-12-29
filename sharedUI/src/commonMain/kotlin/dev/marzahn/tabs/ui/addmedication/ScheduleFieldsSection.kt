package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.formatUnitWithoutNumber
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_add_time
import dev.marzahn.tabs.ui.resources.add_medication_amount_label
import dev.marzahn.tabs.ui.resources.add_medication_error_amount
import dev.marzahn.tabs.ui.resources.add_medication_error_time_duplicate
import dev.marzahn.tabs.ui.resources.add_medication_error_time_missing
import dev.marzahn.tabs.ui.resources.add_medication_fraction_half
import dev.marzahn.tabs.ui.resources.add_medication_fraction_half_spoken
import dev.marzahn.tabs.ui.resources.add_medication_fraction_quarter
import dev.marzahn.tabs.ui.resources.add_medication_fraction_quarter_spoken
import dev.marzahn.tabs.ui.resources.add_medication_fraction_three_quarters
import dev.marzahn.tabs.ui.resources.add_medication_fraction_three_quarters_spoken
import dev.marzahn.tabs.ui.resources.add_medication_remove_time
import dev.marzahn.tabs.ui.resources.add_medication_section_schedule
import dev.marzahn.tabs.ui.resources.edit_medication_schedule_info
import dev.marzahn.tabs.ui.resources.edit_medication_unit_changed_info
import dev.marzahn.tabs.ui.resources.edit_medication_unit_changed_info_no_unit
import dev.marzahn.tabs.ui.resources.ic_addmed_add
import dev.marzahn.tabs.ui.resources.ic_addmed_check
import dev.marzahn.tabs.ui.resources.ic_addmed_delete
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.resources.schedule_time_heading
import dev.marzahn.tabs.ui.resources.schedule_time_label
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val AmountFieldWidth = 104.dp
private val ChipIconSize = 16.dp

@Composable
internal fun ScheduleSection(
  state: AddMedicationUiState,
  is24Hour: Boolean,
  focusRegistry: AddMedicationFocusRegistry,
  onPickTime: (Int) -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing

  FormSection(
    title = stringResource(Res.string.add_medication_section_schedule),
    modifier = modifier,
  ) {
    if (state.isEditMode) {
      val infoText = when {
        !state.unitChangedClearedAmounts -> stringResource(Res.string.edit_medication_schedule_info)
        state.unit.isNotBlank() -> stringResource(
          Res.string.edit_medication_unit_changed_info,
          formatUnitWithoutNumber(state.unit),
        )
        else -> stringResource(Res.string.edit_medication_unit_changed_info_no_unit)
      }
      FormInfoCard(heading = null, text = infoText)
    }

    state.times.forEachIndexed { index, entry ->
      key(entry.id) {
        ScheduleTimeCard(
          heading = stringResource(Res.string.schedule_time_heading, index + 1),
          entry = entry,
          state = state,
          is24Hour = is24Hour,
          focusRegistry = focusRegistry,
          onPickTime = { onPickTime(entry.id) },
          onEvent = onEvent,
        )
      }
    }

    FilledTonalButton(
      onClick = { onEvent(AddMedicationEvent.AddTime) },
      colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      ),
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_addmed_add),
        contentDescription = null,
        modifier = Modifier.size(TabsTheme.sizes.noticeIcon),
      )
      Spacer(Modifier.width(spacing.small))
      Text(text = stringResource(Res.string.add_medication_add_time))
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScheduleTimeCard(
  heading: String,
  entry: TimeEntryUiState,
  state: AddMedicationUiState,
  is24Hour: Boolean,
  focusRegistry: AddMedicationFocusRegistry,
  onPickTime: () -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  val spacing = TabsTheme.spacing
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = MaterialTheme.shapes.largeIncreased,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(spacing.large),
      verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
      TimeCardHeaderRow(
        heading = heading,
        canRemove = state.times.size > 1,
        onRemove = { onEvent(AddMedicationEvent.RemoveTime(entry.id)) },
      )
      ScheduleFields(entry, state, is24Hour, focusRegistry, onPickTime, onEvent)
      if (state.amountInputMode == AmountInputMode.Fractional) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
          FractionChips(
            selectedFraction = entry.fraction,
            onFractionToggle = { onEvent(AddMedicationEvent.FractionToggled(entry.id, it)) },
          )
        }
      }
    }
  }
}

@Composable
private fun TimeCardHeaderRow(
  heading: String,
  canRemove: Boolean,
  onRemove: () -> Unit,
) {
  val sizes = TabsTheme.sizes
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      text = heading,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )

    if (canRemove) {
      IconButton(
        onClick = onRemove,
        modifier = Modifier.size(sizes.minTouchTarget),
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_addmed_delete),
          contentDescription = stringResource(Res.string.add_medication_remove_time),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleFields(
  entry: TimeEntryUiState,
  state: AddMedicationUiState,
  is24Hour: Boolean,
  focusRegistry: AddMedicationFocusRegistry,
  onPickTime: () -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  val spacing = TabsTheme.spacing
  val timeLabel = stringResource(Res.string.schedule_time_label)
  val amountLabel = stringResource(Res.string.add_medication_amount_label)
  val unit = state.unit.trim()
  val timeStyle = MaterialTheme.typography.titleLarge.tabularFigures()
  val bodyStyle = MaterialTheme.typography.bodyLarge
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  fun width(text: String, style: TextStyle = bodyStyle) =
    with(density) { measurer.measure(text, style).size.width.toDp() }

  val clockWidth = maxOf(
    width(formatClockTime(LocalTime(10, 0), is24Hour), timeStyle),
    width(formatClockTime(LocalTime(22, 0), is24Hour), timeStyle),
    width(timeLabel),
  ) + spacing.large * 2
  val iconSpace = TabsTheme.sizes.minTouchTarget - spacing.medium
  val amountWidth = width(amountLabel) + spacing.large * 2
  val unitSpace = if (unit.isEmpty()) 0.dp else width(unit) + spacing.small
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val half = with(density) { ((constraints.maxWidth - spacing.medium.roundToPx()) / 2).toDp() }
    val fieldWidth = if (half >= maxOf(clockWidth + iconSpace, amountWidth + unitSpace)) half else maxWidth
    val showIcon = clockWidth + iconSpace <= fieldWidth
    val inlineUnit = amountWidth + unitSpace <= fieldWidth
    val gap = Arrangement.spacedBy(spacing.medium)
    FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
      val timeTarget = FormErrorTarget.Time(entry.id)
      TimeField(
        label = timeLabel,
        time = entry.time?.let { formatClockTime(it, is24Hour) }.orEmpty(),
        timeError = entry.timeError,
        showIcon = showIcon,
        onPickTime = onPickTime,
        modifier = Modifier.width(fieldWidth)
          .bringIntoViewRequester(focusRegistry.bringIntoViewRequesterFor(timeTarget))
          .focusRequester(focusRegistry.focusRequesterFor(timeTarget)),
      )
      val amountTarget = FormErrorTarget.Amount(entry.id)
      AmountField(
        text = entry.amountText,
        onAmountChange = { onEvent(AddMedicationEvent.AmountChanged(entry.id, it)) },
        amountInputMode = state.amountInputMode,
        isError = entry.amountError,
        unit = if (inlineUnit) unit else "",
        modifier = Modifier.width(fieldWidth)
          .bringIntoViewRequester(focusRegistry.bringIntoViewRequesterFor(amountTarget))
          .focusRequester(focusRegistry.focusRequesterFor(amountTarget)),
        supportingText = if (entry.amountError || !inlineUnit) {
          {
            Column {
              if (!inlineUnit) Text(unit, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (entry.amountError) Text(stringResource(Res.string.add_medication_error_amount))
            }
          }
        } else null,
      )
    }
  }
}

@Composable
private fun TimeField(
  label: String,
  time: String,
  timeError: TimeError?,
  showIcon: Boolean,
  onPickTime: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val message = when (timeError) {
    TimeError.Missing -> stringResource(Res.string.add_medication_error_time_missing)
    TimeError.Duplicate -> stringResource(Res.string.add_medication_error_time_duplicate)
    null -> null
  }
  val colors = MaterialTheme.colorScheme
  val accent = if (message == null) colors.onSurfaceVariant else colors.error
  Box(
    modifier.clickable(role = Role.Button, onClick = onPickTime).clearAndSetSemantics {
      contentDescription = label
      if (time.isNotEmpty()) stateDescription = time
      if (message != null) error(message)
    },
  ) {
    OutlinedTextField(
      value = time,
      onValueChange = {},
      enabled = false,
      readOnly = true,
      singleLine = true,
      label = { Text(label) },
      textStyle = MaterialTheme.typography.titleLarge.tabularFigures(),
      trailingIcon = if (showIcon) {
        { Icon(painterResource(Res.drawable.ic_home_clock), contentDescription = null) }
      } else null,
      supportingText = message?.let { { Text(it) } },
      colors = OutlinedTextFieldDefaults.colors(
        disabledTextColor = colors.onSurface,
        disabledLabelColor = accent,
        disabledTrailingIconColor = accent,
        disabledSupportingTextColor = colors.error,
        disabledBorderColor = if (message == null) colors.outline else colors.error,
      ),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun AmountInputRow(
  text: String,
  selectedFraction: AmountFraction?,
  isError: Boolean,
  unit: String,
  amountInputMode: AmountInputMode,
  onAmountChange: (String) -> Unit,
  onFractionToggle: (AmountFraction) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(spacing.small),
    verticalArrangement = Arrangement.spacedBy(spacing.small, Alignment.CenterVertically),
  ) {
    AmountField(
      text = text,
      onAmountChange = onAmountChange,
      amountInputMode = amountInputMode,
      isError = isError,
      modifier = Modifier.width(AmountFieldWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)),
    )

    if (amountInputMode == AmountInputMode.Fractional) {
      FractionChips(selectedFraction, onFractionToggle, Modifier.align(Alignment.CenterVertically))
    }

    if (unit.isNotBlank()) {
      Text(
        text = unit.trim(),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .align(Alignment.CenterVertically)
          .padding(start = spacing.extraSmall),
      )
    }
  }
}

@Composable
internal fun AmountField(
  text: String,
  onAmountChange: (String) -> Unit,
  amountInputMode: AmountInputMode,
  isError: Boolean,
  modifier: Modifier = Modifier,
  label: String = stringResource(Res.string.add_medication_amount_label),
  spokenLabel: String = label,
  unit: String = "",
  unitMaxWidth: Dp = Dp.Unspecified,
  supportingText: (@Composable () -> Unit)? = null,
) {
  OutlinedTextField(
    value = text,
    onValueChange = onAmountChange,
    label = { Text(label, modifier = Modifier.clearAndSetSemantics { contentDescription = spokenLabel }) },
    trailingIcon = if (unit.isEmpty()) null else {
      {
        Text(
          text = unit,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.widthIn(max = unitMaxWidth).padding(end = TabsTheme.spacing.large),
        )
      }
    },
    singleLine = true,
    isError = isError,
    supportingText = supportingText,
    shape = MaterialTheme.shapes.extraSmall,
    keyboardOptions = KeyboardOptions(
      keyboardType = if (amountInputMode == AmountInputMode.Decimal) KeyboardType.Decimal else KeyboardType.Number,
    ),
    modifier = modifier,
  )
}

@Composable
internal fun FractionChips(
  selectedFraction: AmountFraction?,
  onFractionToggle: (AmountFraction) -> Unit,
  modifier: Modifier = Modifier,
) {
  AmountFraction.entries.forEach { fraction ->
    FractionChip(
      fraction = fraction,
      selected = selectedFraction == fraction,
      onClick = { onFractionToggle(fraction) },
      modifier = modifier,
    )
  }
}

@Composable
private fun FractionChip(
  fraction: AmountFraction,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = {
      val words = fractionWords(fraction)
      val spoken = stringResource(words.spoken)
      Text(stringResource(words.symbol), Modifier.clearAndSetSemantics { contentDescription = spoken })
    },
    leadingIcon = if (selected) {
      {
        Icon(
          painter = painterResource(Res.drawable.ic_addmed_check),
          contentDescription = null,
          modifier = Modifier.size(ChipIconSize),
        )
      }
    } else {
      null
    },
    colors = FilterChipDefaults.filterChipColors(
      selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
      selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
      selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ),
    modifier = modifier.heightIn(min = TabsTheme.sizes.minTouchTarget),
  )
}

private data class FractionWords(val symbol: StringResource, val spoken: StringResource)

private fun fractionWords(fraction: AmountFraction): FractionWords = when (fraction) {
  AmountFraction.Quarter ->
    FractionWords(Res.string.add_medication_fraction_quarter, Res.string.add_medication_fraction_quarter_spoken)
  AmountFraction.Half ->
    FractionWords(Res.string.add_medication_fraction_half, Res.string.add_medication_fraction_half_spoken)
  AmountFraction.ThreeQuarters -> FractionWords(
    symbol = Res.string.add_medication_fraction_three_quarters,
    spoken = Res.string.add_medication_fraction_three_quarters_spoken,
  )
}
