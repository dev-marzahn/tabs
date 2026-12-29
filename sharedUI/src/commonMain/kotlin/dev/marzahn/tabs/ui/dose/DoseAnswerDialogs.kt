package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.HandlesStayUntilCovered
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_amount_dialog_title
import dev.marzahn.tabs.ui.resources.dose_answer_amount_error
import dev.marzahn.tabs.ui.resources.dose_answer_amount_label
import dev.marzahn.tabs.ui.resources.dose_answer_cancel
import dev.marzahn.tabs.ui.resources.dose_answer_save
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun EditAmountDialog(
  item: DoseAnswerItem,
  onConfirm: (Amount) -> Unit,
  onDismiss: () -> Unit,
) {
  val supportsFractions = item.form.usesVulgarFractions
  val initialParts = splitAmountForEditor(item.effectiveAmount, supportsFractions)
  var textValue by retain(item.doseRef, item.effectiveAmount) { mutableStateOf(initialParts.wholeText) }
  var selectedFraction by retain(item.doseRef, item.effectiveAmount) { mutableStateOf(initialParts.fraction) }
  var showError by retain(item.doseRef, item.effectiveAmount) { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(Res.string.dose_answer_amount_dialog_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium)) {
        HandlesStayUntilCovered {
          AmountEditorField(
            value = textValue,
            unit = item.unit,
            isDecimal = item.form == MedicationForm.Liquid,
            showError = showError,
            onValueChange = {
              textValue = it
              showError = false
            },
          )
        }
        if (supportsFractions) {
          AmountFractionChips(
            selectedFraction = selectedFraction,
            onSelect = { option ->
              selectedFraction = if (selectedFraction == option) null else option
              showError = false
            },
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val parsed = parseEditorAmount(textValue, selectedFraction)
          if (parsed != null) onConfirm(parsed) else showError = true
        },
      ) {
        Text(text = stringResource(Res.string.dose_answer_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(Res.string.dose_answer_cancel))
      }
    },
  )
}

@Composable
private fun AmountEditorField(
  value: String,
  unit: String,
  isDecimal: Boolean,
  showError: Boolean,
  onValueChange: (String) -> Unit,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(text = stringResource(Res.string.dose_answer_amount_label)) },
    suffix = { Text(text = unit) },
    isError = showError,
    singleLine = true,
    keyboardOptions = KeyboardOptions(
      keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number,
    ),
    supportingText = if (showError) {
      { Text(text = stringResource(Res.string.dose_answer_amount_error)) }
    } else {
      null
    },
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun AmountFractionChips(
  selectedFraction: FractionOption?,
  onSelect: (FractionOption) -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small),
    modifier = Modifier.padding(top = TabsTheme.spacing.extraSmall),
  ) {
    FractionOption.entries.forEach { option ->
      FilterChip(
        selected = selectedFraction == option,
        onClick = { onSelect(option) },
        label = { Text(text = option.label) },
      )
    }
  }
}
