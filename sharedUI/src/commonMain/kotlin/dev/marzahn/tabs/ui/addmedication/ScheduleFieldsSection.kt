package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_add_time
import dev.marzahn.tabs.ui.resources.add_medication_amount_label
import dev.marzahn.tabs.ui.resources.add_medication_error_amount
import dev.marzahn.tabs.ui.resources.add_medication_error_time_duplicate
import dev.marzahn.tabs.ui.resources.add_medication_error_time_missing
import dev.marzahn.tabs.ui.resources.add_medication_fraction_half
import dev.marzahn.tabs.ui.resources.add_medication_fraction_quarter
import dev.marzahn.tabs.ui.resources.add_medication_fraction_three_quarters
import dev.marzahn.tabs.ui.resources.add_medication_remove_time
import dev.marzahn.tabs.ui.resources.add_medication_section_schedule
import dev.marzahn.tabs.ui.resources.add_medication_set_time
import dev.marzahn.tabs.ui.resources.edit_medication_schedule_info
import dev.marzahn.tabs.ui.resources.edit_medication_unit_changed_info
import dev.marzahn.tabs.ui.resources.edit_medication_unit_changed_info_no_unit
import dev.marzahn.tabs.ui.resources.ic_addmed_add
import dev.marzahn.tabs.ui.resources.ic_addmed_check
import dev.marzahn.tabs.ui.resources.ic_addmed_delete
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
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

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(spacing.medium),
  ) {
    Text(
      text = stringResource(Res.string.add_medication_section_schedule),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
    )

    if (state.isEditMode) {
      val infoText = when {
        !state.unitChangedClearedAmounts -> stringResource(Res.string.edit_medication_schedule_info)
        state.unit.trim().isNotEmpty() -> stringResource(
          Res.string.edit_medication_unit_changed_info,
          state.unit.trim(),
        )
        else -> stringResource(Res.string.edit_medication_unit_changed_info_no_unit)
      }
      FormInfoCard(text = infoText)
    }

    state.times.forEach { entry ->
      ScheduleTimeCard(
        entry = entry,
        state = state,
        is24Hour = is24Hour,
        focusRegistry = focusRegistry,
        onPickTime = { onPickTime(entry.id) },
        onEvent = onEvent,
      )
    }

    TextButton(
      onClick = { onEvent(AddMedicationEvent.AddTime) },
      modifier = Modifier.heightIn(min = TabsTheme.sizes.minTouchTarget),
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

@Composable
private fun ScheduleTimeCard(
  entry: TimeEntryUiState,
  state: AddMedicationUiState,
  is24Hour: Boolean,
  focusRegistry: AddMedicationFocusRegistry,
  onPickTime: () -> Unit,
  onEvent: (AddMedicationEvent) -> Unit,
) {
  val spacing = TabsTheme.spacing
  Surface(
    color = TabsTheme.colors.rowContainer,
    shape = MaterialTheme.shapes.largeIncreased,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(spacing.large),
      verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
      TimeCardHeaderRow(
        entry = entry,
        canRemove = state.times.size > 1,
        is24Hour = is24Hour,
        focusRegistry = focusRegistry,
        onPickTime = onPickTime,
        onRemove = { onEvent(AddMedicationEvent.RemoveTime(entry.id)) },
      )
      if (entry.timeError != null) {
        val errorRes = when (entry.timeError) {
          TimeError.Missing -> Res.string.add_medication_error_time_missing
          TimeError.Duplicate -> Res.string.add_medication_error_time_duplicate
        }
        Text(
          text = stringResource(errorRes),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
      AmountInputRow(
        text = entry.amountText,
        selectedFraction = entry.fraction,
        isError = entry.amountError,
        unit = state.unit,
        amountInputMode = state.amountInputMode,
        onAmountChange = { onEvent(AddMedicationEvent.AmountChanged(entry.id, it)) },
        onFractionToggle = { onEvent(AddMedicationEvent.FractionToggled(entry.id, it)) },
        modifier = Modifier.bringIntoViewRequester(
          focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.Amount(entry.id)),
        ),
        focusRequester = focusRegistry.focusRequesterFor(FormErrorTarget.Amount(entry.id)),
      )
      if (entry.amountError) {
        Text(
          text = stringResource(Res.string.add_medication_error_amount),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeCardHeaderRow(
  entry: TimeEntryUiState,
  canRemove: Boolean,
  is24Hour: Boolean,
  focusRegistry: AddMedicationFocusRegistry,
  onPickTime: () -> Unit,
  onRemove: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .bringIntoViewRequester(
        focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.Time(entry.id)),
      ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    FilledTonalButton(
      onClick = onPickTime,
      shape = MaterialTheme.shapes.large,
      colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      ),
      contentPadding = PaddingValues(horizontal = spacing.extraLarge, vertical = spacing.small),
      modifier = Modifier
        .heightIn(min = sizes.minTouchTarget)
        .focusRequester(focusRegistry.focusRequesterFor(FormErrorTarget.Time(entry.id))),
    ) {
      val timeText = entry.time?.let { formatClockTime(it, is24Hour) }
        ?: stringResource(Res.string.add_medication_set_time)
      Text(
        text = timeText,
        style = MaterialTheme.typography.headlineMediumEmphasized.tabularFigures(),
      )
    }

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
  focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
) {
  val spacing = TabsTheme.spacing
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(spacing.small),
    verticalArrangement = Arrangement.spacedBy(spacing.small, Alignment.CenterVertically),
  ) {
    OutlinedTextField(
      value = text,
      onValueChange = onAmountChange,
      label = { Text(stringResource(Res.string.add_medication_amount_label)) },
      singleLine = true,
      isError = isError,
      shape = MaterialTheme.shapes.extraSmall,
      keyboardOptions = KeyboardOptions(
        keyboardType = if (amountInputMode == AmountInputMode.Decimal) {
          KeyboardType.Decimal
        } else {
          KeyboardType.Number
        },
      ),
      modifier = Modifier
        .width(AmountFieldWidth * LocalDensity.current.fontScale.coerceAtLeast(1f))
        .then(if (focusRequester == null) Modifier else Modifier.focusRequester(focusRequester)),
    )

    if (amountInputMode == AmountInputMode.Fractional) {
      AmountFraction.entries.forEach { fraction ->
        FractionChip(
          fraction = fraction,
          selected = selectedFraction == fraction,
          onClick = { onFractionToggle(fraction) },
          modifier = Modifier.align(Alignment.CenterVertically),
        )
      }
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
private fun FractionChip(
  fraction: AmountFraction,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(stringResource(fractionLabelRes(fraction))) },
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

private fun fractionLabelRes(fraction: AmountFraction): StringResource = when (fraction) {
  AmountFraction.Quarter -> Res.string.add_medication_fraction_quarter
  AmountFraction.Half -> Res.string.add_medication_fraction_half
  AmountFraction.ThreeQuarters -> Res.string.add_medication_fraction_three_quarters
}
