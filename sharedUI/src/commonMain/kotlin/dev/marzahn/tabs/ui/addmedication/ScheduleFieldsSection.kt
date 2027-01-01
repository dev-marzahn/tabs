package dev.marzahn.tabs.ui.addmedication

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.formatUnitWithoutNumber
import dev.marzahn.tabs.ui.common.FormCard
import dev.marzahn.tabs.ui.common.FormInfoCard
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.FormPartList
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.FractionsPart
import dev.marzahn.tabs.ui.common.QuantityTextField
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.TabsIconButton
import dev.marzahn.tabs.ui.common.TabsIconButtonStyle
import dev.marzahn.tabs.ui.common.TimeField
import dev.marzahn.tabs.ui.common.fieldIconWidth
import dev.marzahn.tabs.ui.common.fieldSupport
import dev.marzahn.tabs.ui.common.fieldWidthAround
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.rememberLineWidths
import dev.marzahn.tabs.ui.common.timeFieldStyle
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_add_time
import dev.marzahn.tabs.ui.resources.add_medication_amount_label
import dev.marzahn.tabs.ui.resources.add_medication_error_amount
import dev.marzahn.tabs.ui.resources.add_medication_error_time_duplicate
import dev.marzahn.tabs.ui.resources.add_medication_error_time_missing
import dev.marzahn.tabs.ui.resources.add_medication_remove_time
import dev.marzahn.tabs.ui.resources.add_medication_section_schedule
import dev.marzahn.tabs.ui.resources.edit_medication_schedule_info
import dev.marzahn.tabs.ui.resources.edit_medication_unit_changed_info
import dev.marzahn.tabs.ui.resources.edit_medication_unit_changed_info_no_unit
import dev.marzahn.tabs.ui.resources.ic_addmed_add
import dev.marzahn.tabs.ui.resources.ic_addmed_delete
import dev.marzahn.tabs.ui.resources.schedule_time_heading
import dev.marzahn.tabs.ui.resources.schedule_time_label
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

private data class NumberedTime(val number: Int, val entry: TimeEntryUiState)

private data class ScheduleNote(val text: String, val isAboutTheUnit: Boolean)

@Composable
internal fun ScheduleSection(
  state: AddMedicationUiState,
  context: MedicationFormContext,
  onPickTime: (Int) -> Unit,
  modifier: Modifier = Modifier,
) = FormSection(stringResource(Res.string.add_medication_section_schedule), modifier) {
  val gapBelow = Modifier.padding(bottom = TabsTheme.spacing.medium)
  Column {
    FormPart(shown = scheduleNote(state), keyOf = { it.isAboutTheUnit }) { note ->
      FormInfoCard(heading = null, text = note.text, modifier = gapBelow)
    }
    FormPartList(
      shown = state.times.mapIndexed { index, entry -> NumberedTime(index + 1, entry) },
      keyOf = { it.entry.id },
    ) { (number, entry) ->
      FormCard(gapBelow) {
        TimeCardHeading(
          text = stringResource(Res.string.schedule_time_heading, number),
          canRemove = state.times.size > 1,
          onRemove = { context.onEvent(AddMedicationEvent.RemoveTime(entry.id)) },
        )
        TimeCardFields(entry, state, context, onPickTime = { onPickTime(entry.id) })
      }
    }
    TabsButton(
      label = stringResource(Res.string.add_medication_add_time),
      onClick = { context.onEvent(AddMedicationEvent.AddTime) },
      style = TabsButtonStyle.Tonal,
      icon = Res.drawable.ic_addmed_add,
    )
  }
}

@Composable
private fun scheduleNote(state: AddMedicationUiState): ScheduleNote? = when {
  !state.isEditMode -> null
  !state.unitChangedClearedAmounts ->
    ScheduleNote(stringResource(Res.string.edit_medication_schedule_info), isAboutTheUnit = false)
  state.unit.isBlank() ->
    ScheduleNote(stringResource(Res.string.edit_medication_unit_changed_info_no_unit), isAboutTheUnit = true)
  else -> ScheduleNote(
    stringResource(Res.string.edit_medication_unit_changed_info, formatUnitWithoutNumber(state.unit)),
    isAboutTheUnit = true,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeCardHeading(text: String, canRemove: Boolean, onRemove: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      text = text,
      style = MaterialTheme.typography.titleSmallEmphasized,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Box(Modifier.offset(x = TabsTheme.spacing.large).height(0.dp).wrapContentHeight(unbounded = true)) {
      RemoveTimeButton(canRemove, onRemove)
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RemoveTimeButton(isShown: Boolean, onRemove: () -> Unit) {
  val motion = MaterialTheme.motionScheme
  AnimatedVisibility(
    visible = isShown,
    exit = fadeOut(motion.fastEffectsSpec()),
    enter = fadeIn(motion.defaultEffectsSpec()),
  ) {
    TabsIconButton(
      icon = Res.drawable.ic_addmed_delete,
      label = stringResource(Res.string.add_medication_remove_time),
      onClick = onRemove,
      style = TabsIconButtonStyle.Plain,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeCardFields(
  entry: TimeEntryUiState,
  state: AddMedicationUiState,
  context: MedicationFormContext,
  onPickTime: () -> Unit,
) {
  val timeWidth = widestTimeField(context.is24Hour)
  Column {
    FieldPair(
      widestField = maxOf(timeWidth + fieldIconWidth(), widestAmountField(state.unit.trim())),
      gap = TabsTheme.spacing.medium,
      first = {
        TimeField(
          label = stringResource(Res.string.schedule_time_label),
          time = entry.time?.let { formatClockTime(it, context.is24Hour) }.orEmpty(),
          support = fieldSupport(entry.timeError?.let { timeErrorText(it) }),
          focus = context.focusRegistry.focusFor(FormErrorTarget.Time(entry.id)),
          onClick = onPickTime,
          widthWithoutIcon = timeWidth,
        )
      },
      second = {
        QuantityTextField(
          text = entry.amountText,
          onTextChange = { context.onEvent(AddMedicationEvent.AmountChanged(entry.id, it)) },
          inputMode = state.amountInputMode,
          unit = state.unit,
          support = fieldSupport(
            if (entry.amountError) stringResource(Res.string.add_medication_error_amount) else null,
          ),
          modifier = context.focusRegistry.focusFor(FormErrorTarget.Amount(entry.id)).modifier,
        )
      },
    )
    FractionsPart(
      inputMode = state.amountInputMode,
      selectedFraction = entry.fraction,
      onFractionToggle = { context.onEvent(AddMedicationEvent.FractionToggled(entry.id, it)) },
    )
  }
}

@Composable
private fun widestTimeField(is24Hour: Boolean): Dp {
  val widths = rememberLineWidths()
  val clockTimes = listOf(LocalTime(10, 0), LocalTime(22, 0)).map { formatClockTime(it, is24Hour) }
  return fieldWidthAround(
    maxOf(
      widths.widest(clockTimes, timeFieldStyle()),
      widths.of(stringResource(Res.string.schedule_time_label), MaterialTheme.typography.bodyLarge),
    ),
  )
}

@Composable
private fun widestAmountField(unit: String): Dp {
  val widths = rememberLineWidths()
  val style = MaterialTheme.typography.bodyLarge
  val label = widths.of(stringResource(Res.string.add_medication_amount_label), style)
  return fieldWidthAround(if (unit.isEmpty()) label else label + TabsTheme.spacing.small + widths.of(unit, style))
}

@Composable
private fun timeErrorText(error: TimeError): String = stringResource(
  when (error) {
    TimeError.Missing -> Res.string.add_medication_error_time_missing
    TimeError.Duplicate -> Res.string.add_medication_error_time_duplicate
  },
)
