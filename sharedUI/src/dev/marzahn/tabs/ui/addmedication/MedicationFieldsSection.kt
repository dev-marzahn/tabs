package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.DropdownField
import dev.marzahn.tabs.ui.common.FormCard
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.TypedField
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
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MedicationSection(
  state: AddMedicationUiState,
  context: MedicationFormContext,
  modifier: Modifier = Modifier,
) {
  FormSection(
    title = stringResource(Res.string.add_medication_section_medication),
    modifier = modifier,
  ) {
    Column {
      FormCard {
        MedicationNameField(state, context)
        TypedField(
          value = state.strength,
          onValueChange = { context.onEvent(AddMedicationEvent.StrengthChanged(it)) },
          label = stringResource(Res.string.add_medication_strength_label),
          help = stringResource(Res.string.add_medication_strength_help),
        )
        MedicationFormField(state, context)
        MedicationUnitField(state, context)
      }
      FormPart(shown = state.unitWhoseStockStops) { savedUnit ->
        UnitStopsStockCard(savedUnit, typedUnit = state.unit, Modifier.padding(top = TabsTheme.spacing.medium))
      }
    }
  }
}

@Composable
private fun MedicationNameField(
  state: AddMedicationUiState,
  context: MedicationFormContext,
) {
  TypedField(
    value = state.name,
    onValueChange = { context.onEvent(AddMedicationEvent.NameChanged(it.replace('\n', ' '))) },
    label = stringResource(Res.string.add_medication_name_label),
    error = if (state.nameError) stringResource(Res.string.add_medication_error_name) else null,
    maxLines = 3,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    modifier = context.focusRegistry.focusFor(FormErrorTarget.Name).modifier
      .tabLeavesMultilineField(LocalFocusManager.current),
  )
}

@Composable
private fun MedicationFormField(
  state: AddMedicationUiState,
  context: MedicationFormContext,
) {
  val focus = context.focusRegistry.focusFor(FormErrorTarget.Form)
  DropdownField(
    value = state.form?.let { stringResource(formLabelRes(it)) }.orEmpty(),
    label = stringResource(Res.string.add_medication_form_label),
    options = MedicationForm.entries,
    optionLabel = { stringResource(formLabelRes(it)) },
    onSelect = { context.onEvent(AddMedicationEvent.FormSelected(it)) },
    isError = state.formError,
    supportingText = if (state.formError) stringResource(Res.string.add_medication_error_form) else null,
    modifier = focus.wholeFieldModifier,
    fieldModifier = focus.cursorModifier,
  )
}

@Composable
private fun MedicationUnitField(
  state: AddMedicationUiState,
  context: MedicationFormContext,
) {
  if (state.isUnitLocked) {
    LockedFormField(
      label = stringResource(Res.string.add_medication_unit_label),
      value = state.unit,
      helpText = stringResource(Res.string.edit_medication_unit_locked_help),
    )
    return
  }
  TypedField(
    value = state.unit,
    onValueChange = { context.onEvent(AddMedicationEvent.UnitChanged(it)) },
    label = stringResource(Res.string.add_medication_unit_label),
    error = if (state.unitError) stringResource(Res.string.add_medication_error_unit) else null,
    help = stringResource(Res.string.add_medication_unit_help),
    modifier = context.focusRegistry.focusFor(FormErrorTarget.Unit).modifier,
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
