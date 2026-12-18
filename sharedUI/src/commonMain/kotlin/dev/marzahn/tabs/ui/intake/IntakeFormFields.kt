package dev.marzahn.tabs.ui.intake

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.addmedication.AmountInputRow
import dev.marzahn.tabs.ui.common.displayLabel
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
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun IntakeSection(
  title: StringResource,
  content: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small)) {
    Text(
      text = stringResource(title),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
    )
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
  var expanded by remember { mutableStateOf(false) }
  val errors = state.errors
  val isError = errors.medicationMissing || errors.medicationGone
  val supportingText = when {
    errors.medicationGone -> stringResource(Res.string.intake_error_medication_gone)
    errors.medicationMissing -> stringResource(Res.string.intake_error_medication)
    state.showChoicesHelp -> stringResource(Res.string.intake_medication_help)
    else -> null
  }
  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = it && !state.isSaving },
  ) {
    OutlinedTextField(
      value = state.draft.medication?.displayLabel()
        ?: stringResource(Res.string.intake_medication_placeholder),
      onValueChange = {},
      readOnly = true,
      singleLine = true,
      isError = isError,
      label = { Text(stringResource(Res.string.intake_medication_label)) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      supportingText = supportingText?.let { text -> { Text(text) } },
      shape = MaterialTheme.shapes.extraSmall,
      textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = if (state.draft.medication == null) {
          MaterialTheme.colorScheme.onSurfaceVariant
        } else {
          Color.Unspecified
        },
      ),
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      state.choices.forEach { medication ->
        DropdownMenuItem(
          text = { Text(medication.displayLabel()) },
          onClick = {
            onSelect(medication)
            expanded = false
          },
          contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
        )
      }
    }
  }
}

@Composable
private fun LockedMedicationField(medication: Medication?) {
  OutlinedTextField(
    value = medication?.displayLabel().orEmpty(),
    onValueChange = {},
    readOnly = true,
    enabled = false,
    singleLine = true,
    label = { Text(stringResource(Res.string.intake_medication_label)) },
    trailingIcon = {
      Icon(
        painter = painterResource(Res.drawable.ic_intake_lock),
        contentDescription = stringResource(Res.string.intake_medication_locked_cd),
      )
    },
    supportingText = { Text(stringResource(Res.string.intake_medication_locked_help)) },
    shape = MaterialTheme.shapes.extraSmall,
    colors = OutlinedTextFieldDefaults.colors(
      disabledTextColor = MaterialTheme.colorScheme.onSurface,
      disabledBorderColor = MaterialTheme.colorScheme.outline,
      disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
      disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
      disabledSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    modifier = Modifier.fillMaxWidth(),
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
  val isError = time.isError
  val borderColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
  val labelColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
  IntakeSection(title = Res.string.intake_section_taken_at) {
    Box(modifier = Modifier.fillMaxWidth()) {
      OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        enabled = false,
        singleLine = true,
        isError = isError,
        shape = MaterialTheme.shapes.extraSmall,
        label = { Text(stringResource(Res.string.intake_time_label)) },
        trailingIcon = {
          Icon(painter = painterResource(Res.drawable.ic_home_clock), contentDescription = null)
        },
        supportingText = {
          Text(
            stringResource(
              when {
                time.isSkipped -> Res.string.intake_time_gap
                time.isLaterThanNow -> Res.string.intake_error_later_than_now
                else -> Res.string.intake_time_help
              },
            ),
          )
        },
        textStyle = MaterialTheme.typography.bodyLarge.tabularFigures(),
        colors = OutlinedTextFieldDefaults.colors(
          disabledTextColor = MaterialTheme.colorScheme.onSurface,
          disabledBorderColor = borderColor,
          disabledLabelColor = labelColor,
          disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
          disabledSupportingTextColor = labelColor,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .clickable(role = Role.Button, onClick = onClick),
      )
    }
  }
}

@Composable
private fun FieldSupportingText(text: String, isError: Boolean) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = TabsTheme.spacing.large),
  )
}
