package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun TypedField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  error: String? = null,
  help: String? = null,
  suffix: String? = null,
  maxLines: Int = 1,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  trailingIcon: (@Composable () -> Unit)? = null,
) = FormTextField(
  value = value,
  onValueChange = onValueChange,
  label = FieldLabel(label),
  modifier = modifier,
  support = fieldSupport(error, help),
  suffix = suffix,
  end = trailingIcon?.let(FieldEnd::Icon),
  maxLines = maxLines,
  keyboardOptions = keyboardOptions,
)
