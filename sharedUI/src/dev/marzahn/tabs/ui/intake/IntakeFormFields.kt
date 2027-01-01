package dev.marzahn.tabs.ui.intake

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.common.DropdownField
import dev.marzahn.tabs.ui.common.FieldFocus
import dev.marzahn.tabs.ui.common.FieldSupport
import dev.marzahn.tabs.ui.common.FormCard
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.FractionsPart
import dev.marzahn.tabs.ui.common.QuantityTextField
import dev.marzahn.tabs.ui.common.ReadOnlyField
import dev.marzahn.tabs.ui.common.TimeField
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.fieldIcon
import dev.marzahn.tabs.ui.common.fieldSupport
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicationSection(
  state: IntakeUiState.Form,
  focus: FieldFocus,
  onSelect: (Medication) -> Unit,
) {
  FormSection(stringResource(Res.string.intake_section_medication)) {
    FormCard {
      if (state.isEdit) {
        LockedMedicationField(medication = state.draft.medication)
      } else {
        DropdownField(
          value = state.draft.medication?.displayLabel()
            ?: stringResource(Res.string.intake_medication_placeholder),
          label = stringResource(Res.string.intake_medication_label),
          options = state.choices,
          optionLabel = { it.displayLabel() },
          onSelect = onSelect,
          isError = state.errors.medication,
          supportingText = state.medicationSupport()?.let { stringResource(it) },
          modifier = focus.wholeFieldModifier,
          fieldModifier = focus.cursorModifier,
          canOpen = !state.isSaving,
          optionPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
          maxLines = Int.MAX_VALUE,
        )
      }
    }
  }
}

private fun IntakeUiState.Form.medicationSupport(): StringResource? = when {
  errors.medicationGone -> Res.string.intake_error_medication_gone
  errors.medicationMissing -> Res.string.intake_error_medication
  showChoicesHelp -> Res.string.intake_medication_help
  else -> null
}

@Composable
private fun LockedMedicationField(medication: Medication?) {
  ReadOnlyField(
    value = medication?.displayLabel().orEmpty(),
    label = stringResource(Res.string.intake_medication_label),
    trailingIcon = fieldIcon(Res.drawable.ic_intake_lock, stringResource(Res.string.intake_medication_locked_cd)),
    enabled = false,
    supportingText = stringResource(Res.string.intake_medication_locked_help),
    maxLines = Int.MAX_VALUE,
  )
}

@Composable
internal fun AmountSection(
  state: IntakeUiState.Form,
  focus: FieldFocus,
  onAmountChange: (String) -> Unit,
  onFractionToggle: (AmountFraction) -> Unit,
) {
  val draft = state.draft
  val error = if (state.errors.amount) stringResource(Res.string.intake_error_amount) else null
  FormSection(stringResource(Res.string.intake_section_amount)) {
    FormCard {
      Column {
        QuantityTextField(
          text = draft.amountText,
          onTextChange = onAmountChange,
          inputMode = draft.amountInputMode,
          unit = draft.medication?.unit.orEmpty(),
          support = fieldSupport(error, help = stringResource(Res.string.intake_amount_help)),
          modifier = focus.modifier,
        )
        FractionsPart(draft.amountInputMode, draft.fraction, onFractionToggle)
      }
    }
  }
}

@Composable
internal fun TakenAtSection(
  time: IntakeTimeField,
  focus: FieldFocus,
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
  FormSection(stringResource(Res.string.intake_section_taken_at)) {
    FormCard {
      TimeField(
        label = stringResource(Res.string.intake_time_label),
        time = value,
        support = FieldSupport(stringResource(supporting), time.isError),
        focus = focus,
        onClick = onClick,
      )
    }
  }
}
