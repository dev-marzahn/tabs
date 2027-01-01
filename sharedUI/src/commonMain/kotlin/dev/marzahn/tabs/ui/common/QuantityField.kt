package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_amount_label
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun QuantityTextField(
  text: String,
  onTextChange: (String) -> Unit,
  inputMode: AmountInputMode,
  unit: String,
  support: FieldSupport?,
  modifier: Modifier = Modifier,
  label: FieldLabel = FieldLabel(stringResource(Res.string.add_medication_amount_label)),
) = FormTextField(
  value = text,
  onValueChange = onTextChange,
  label = label,
  modifier = modifier,
  support = support,
  end = unit.trim().ifEmpty { null }?.let(FieldEnd::Measure),
  keyboardOptions = KeyboardOptions(
    keyboardType = if (inputMode == AmountInputMode.Decimal) KeyboardType.Decimal else KeyboardType.Number,
  ),
)
