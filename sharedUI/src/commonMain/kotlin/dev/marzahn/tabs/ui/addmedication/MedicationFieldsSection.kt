package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.tabLeavesMultilineField
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_error_form
import dev.marzahn.tabs.ui.resources.add_medication_error_name
import dev.marzahn.tabs.ui.resources.add_medication_error_unit
import dev.marzahn.tabs.ui.resources.add_medication_form_capsule
import dev.marzahn.tabs.ui.resources.add_medication_form_cream
import dev.marzahn.tabs.ui.resources.add_medication_form_drops
import dev.marzahn.tabs.ui.resources.add_medication_form_inhaler
import dev.marzahn.tabs.ui.resources.add_medication_form_injection
import dev.marzahn.tabs.ui.resources.add_medication_form_label
import dev.marzahn.tabs.ui.resources.add_medication_form_liquid
import dev.marzahn.tabs.ui.resources.add_medication_form_other
import dev.marzahn.tabs.ui.resources.add_medication_form_patch
import dev.marzahn.tabs.ui.resources.add_medication_form_sachet
import dev.marzahn.tabs.ui.resources.add_medication_form_tablet
import dev.marzahn.tabs.ui.resources.add_medication_name_label
import dev.marzahn.tabs.ui.resources.add_medication_section_medication
import dev.marzahn.tabs.ui.resources.add_medication_strength_help
import dev.marzahn.tabs.ui.resources.add_medication_strength_label
import dev.marzahn.tabs.ui.resources.add_medication_unit_help
import dev.marzahn.tabs.ui.resources.add_medication_unit_label
import dev.marzahn.tabs.ui.resources.edit_medication_unit_locked_help
import dev.marzahn.tabs.ui.resources.ic_addmed_error
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ErrorIconSize = 20.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MedicationSection(
  state: AddMedicationUiState,
  focusRegistry: AddMedicationFocusRegistry,
  onEvent: (MedicationFormEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  FormSection(
    title = stringResource(Res.string.add_medication_section_medication),
    modifier = modifier,
    spacing = TabsTheme.spacing.extraLarge,
  ) {
    MedicationNameField(state, focusRegistry, onEvent)
    OutlinedTextField(
      value = state.strength,
      onValueChange = { onEvent(AddMedicationEvent.StrengthChanged(it)) },
      label = { Text(stringResource(Res.string.add_medication_strength_label)) },
      singleLine = true,
      shape = MaterialTheme.shapes.extraSmall,
      supportingText = { Text(stringResource(Res.string.add_medication_strength_help)) },
      modifier = Modifier.fillMaxWidth(),
    )
    MedicationFormField(state, focusRegistry, onEvent)
    MedicationUnitField(state, focusRegistry, onEvent)
    val edit = state.mode as? MedicationFormMode.Edit
    if (state.isUnitChanged && edit?.stockLevel != null) {
      UnitStopsStockCard(savedUnit = edit.savedMedication.unit, typedUnit = state.unit)
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MedicationNameField(
  state: AddMedicationUiState,
  focusRegistry: AddMedicationFocusRegistry,
  onEvent: (MedicationFormEvent) -> Unit,
) {
  OutlinedTextField(
    value = state.name,
    onValueChange = { onEvent(AddMedicationEvent.NameChanged(it.replace('\n', ' '))) },
    label = { Text(stringResource(Res.string.add_medication_name_label)) },
    maxLines = 3,
    isError = state.nameError,
    shape = MaterialTheme.shapes.extraSmall,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    trailingIcon = if (state.nameError) ({ FieldErrorIcon() }) else null,
    supportingText = if (state.nameError) {
      { Text(stringResource(Res.string.add_medication_error_name)) }
    } else {
      null
    },
    modifier = Modifier
      .fillMaxWidth()
      .tabLeavesMultilineField(LocalFocusManager.current)
      .bringIntoViewRequester(focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.Name))
      .focusRequester(focusRegistry.focusRequesterFor(FormErrorTarget.Name)),
  )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MedicationFormField(
  state: AddMedicationUiState,
  focusRegistry: AddMedicationFocusRegistry,
  onEvent: (MedicationFormEvent) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = it },
    modifier = Modifier
      .fillMaxWidth()
      .bringIntoViewRequester(focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.Form)),
  ) {
    OutlinedTextField(
      value = state.form?.let { stringResource(formLabelRes(it)) }.orEmpty(),
      onValueChange = {},
      readOnly = true,
      singleLine = true,
      isError = state.formError,
      shape = MaterialTheme.shapes.extraSmall,
      label = { Text(stringResource(Res.string.add_medication_form_label)) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      supportingText = if (state.formError) {
        { Text(stringResource(Res.string.add_medication_error_form)) }
      } else {
        null
      },
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        .focusRequester(focusRegistry.focusRequesterFor(FormErrorTarget.Form)),
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      MedicationForm.entries.forEach { form ->
        DropdownMenuItem(
          text = { Text(stringResource(formLabelRes(form))) },
          onClick = {
            onEvent(AddMedicationEvent.FormSelected(form))
            expanded = false
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MedicationUnitField(
  state: AddMedicationUiState,
  focusRegistry: AddMedicationFocusRegistry,
  onEvent: (MedicationFormEvent) -> Unit,
) {
  if (state.isUnitLocked) {
    LockedFormField(
      label = stringResource(Res.string.add_medication_unit_label),
      value = state.unit,
      helpText = stringResource(Res.string.edit_medication_unit_locked_help),
    )
    return
  }
  OutlinedTextField(
    value = state.unit,
    onValueChange = { onEvent(AddMedicationEvent.UnitChanged(it)) },
    label = { Text(stringResource(Res.string.add_medication_unit_label)) },
    singleLine = true,
    isError = state.unitError,
    shape = MaterialTheme.shapes.extraSmall,
    trailingIcon = if (state.unitError) ({ FieldErrorIcon() }) else null,
    supportingText = {
      val textRes = if (state.unitError) {
        Res.string.add_medication_error_unit
      } else {
        Res.string.add_medication_unit_help
      }
      Text(stringResource(textRes))
    },
    modifier = Modifier
      .fillMaxWidth()
      .bringIntoViewRequester(focusRegistry.bringIntoViewRequesterFor(FormErrorTarget.Unit))
      .focusRequester(focusRegistry.focusRequesterFor(FormErrorTarget.Unit)),
  )
}

@Composable
internal fun FieldErrorIcon() {
  Icon(
    painter = painterResource(Res.drawable.ic_addmed_error),
    contentDescription = null,
    tint = MaterialTheme.colorScheme.error,
    modifier = Modifier.size(ErrorIconSize),
  )
}

internal fun formLabelRes(form: MedicationForm): StringResource = when (form) {
  MedicationForm.Tablet -> Res.string.add_medication_form_tablet
  MedicationForm.Capsule -> Res.string.add_medication_form_capsule
  MedicationForm.Liquid -> Res.string.add_medication_form_liquid
  MedicationForm.Inhaler -> Res.string.add_medication_form_inhaler
  MedicationForm.Patch -> Res.string.add_medication_form_patch
  MedicationForm.Injection -> Res.string.add_medication_form_injection
  MedicationForm.Drops -> Res.string.add_medication_form_drops
  MedicationForm.Sachet -> Res.string.add_medication_form_sachet
  MedicationForm.Cream -> Res.string.add_medication_form_cream
  MedicationForm.Other -> Res.string.add_medication_form_other
}
