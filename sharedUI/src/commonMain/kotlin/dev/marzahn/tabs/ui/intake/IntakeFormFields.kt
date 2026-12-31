package dev.marzahn.tabs.ui.intake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.addmedication.AmountInputRow
import dev.marzahn.tabs.ui.common.DropdownField
import dev.marzahn.tabs.ui.common.FieldSupportingText
import dev.marzahn.tabs.ui.common.PickerField
import dev.marzahn.tabs.ui.common.ReadOnlyField
import dev.marzahn.tabs.ui.common.SectionTitle
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.fieldIcon
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.resources.ic_intake_lock
import dev.marzahn.tabs.ui.resources.intake_amount_help
import dev.marzahn.tabs.ui.resources.intake_error_amount
import dev.marzahn.tabs.ui.resources.intake_error_later_than_now
import dev.marzahn.tabs.ui.resources.intake_error_medication
import dev.marzahn.tabs.ui.resources.intake_error_medication_gone
import dev.marzahn.tabs.ui.resources.intake_medication_help
import dev.marzahn.tabs.ui.resources.intake_medication_label
import dev.marzahn.tabs.ui.resources.intake_medication_locked_cd
import dev.marzahn.tabs.ui.resources.intake_medication_locked_help
import dev.marzahn.tabs.ui.resources.intake_medication_placeholder
import dev.marzahn.tabs.ui.resources.intake_section_amount
import dev.marzahn.tabs.ui.resources.intake_section_medication
import dev.marzahn.tabs.ui.resources.intake_section_taken_at
import dev.marzahn.tabs.ui.resources.intake_time_gap
import dev.marzahn.tabs.ui.resources.intake_time_help
import dev.marzahn.tabs.ui.resources.intake_time_label
import dev.marzahn.tabs.ui.resources.intake_time_now
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun IntakeSection(
  title: StringResource,
  content: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small)) {
    SectionTitle(stringResource(title))
    content()
  }
}

@Composable
internal fun MedicationSection(
  state: IntakeUiState.Form,
  onSelect: (Medication) -> Unit,
) {
  IntakeSection(title = Res.string.intake_section_medication) {
    if (state.isEdit) {
      LockedMedicationField(medication = state.draft.medication)
    } else {
      MedicationDropdown(state = state, onSelect = onSelect)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicationDropdown(
  state: IntakeUiState.Form,
  onSelect: (Medication) -> Unit,
) {
  val errors = state.errors
  val isError = errors.medicationMissing || errors.medicationGone
  val supportingText = when {
    errors.medicationGone -> stringResource(Res.string.intake_error_medication_gone)
    errors.medicationMissing -> stringResource(Res.string.intake_error_medication)
    state.showChoicesHelp -> stringResource(Res.string.intake_medication_help)
    else -> null
  }
  DropdownField(
    value = state.draft.medication?.displayLabel()
      ?: stringResource(Res.string.intake_medication_placeholder),
    label = stringResource(Res.string.intake_medication_label),
    options = state.choices,
    optionLabel = { it.displayLabel() },
    onSelect = onSelect,
    isError = isError,
    supportingText = supportingText,
    canOpen = !state.isSaving,
    textStyle = MaterialTheme.typography.bodyLarge.copy(
      color = if (state.draft.medication == null) {
        MaterialTheme.colorScheme.onSurfaceVariant
      } else {
        Color.Unspecified
      },
    ),
    optionPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
  )
}

@Composable
private fun LockedMedicationField(medication: Medication?) {
  ReadOnlyField(
    value = medication?.displayLabel().orEmpty(),
    label = stringResource(Res.string.intake_medication_label),
    trailingIcon = fieldIcon(Res.drawable.ic_intake_lock, stringResource(Res.string.intake_medication_locked_cd)),
    enabled = false,
    supportingText = stringResource(Res.string.intake_medication_locked_help),
  )
}

@Composable
internal fun AmountSection(
  state: IntakeUiState.Form,
  onAmountChange: (String) -> Unit,
  onFractionToggle: (AmountFraction) -> Unit,
) {
  val draft = state.draft
  IntakeSection(title = Res.string.intake_section_amount) {
    AmountInputRow(
      text = draft.amountText,
      selectedFraction = draft.fraction,
      isError = state.errors.amount,
      unit = draft.medication?.unit.orEmpty(),
      amountInputMode = draft.amountInputMode,
      onAmountChange = onAmountChange,
      onFractionToggle = onFractionToggle,
    )
    FieldSupportingText(
      text = stringResource(
        if (state.errors.amount) Res.string.intake_error_amount else Res.string.intake_amount_help,
      ),
      isError = state.errors.amount,
    )
  }
}

@Composable
internal fun TakenAtSection(
  time: IntakeTimeField,
  is24Hour: Boolean,
  onClick: () -> Unit,
) {
  val formatted = formatClockTime(time.time, is24Hour)
  val value = if (time.isNow) stringResource(Res.string.intake_time_now, formatted) else formatted
  val supporting = when {
    time.isSkipped -> Res.string.intake_time_gap
    time.isLaterThanNow -> Res.string.intake_error_later_than_now
    else -> Res.string.intake_time_help
  }
  IntakeSection(title = Res.string.intake_section_taken_at) {
    PickerField(
      label = stringResource(Res.string.intake_time_label),
      value = value,
      trailingIcon = Res.drawable.ic_home_clock,
      isError = time.isError,
      onClick = onClick,
      modifier = Modifier.fillMaxWidth(),
      supportingText = stringResource(supporting),
    )
  }
}
