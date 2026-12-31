package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_addmed_error
import org.jetbrains.compose.resources.painterResource

private val ErrorIconSize = 20.dp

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
  trailingIcon: (@Composable () -> Unit)? = if (error != null) ({ FieldErrorIcon() }) else null,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    suffix = suffix?.let { { Text(it) } },
    isError = error != null,
    singleLine = maxLines == 1,
    maxLines = maxLines,
    keyboardOptions = keyboardOptions,
    trailingIcon = trailingIcon,
    supportingText = (error ?: help)?.let { { Text(it) } },
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
private fun FieldErrorIcon() {
  Icon(
    painter = painterResource(Res.drawable.ic_addmed_error),
    contentDescription = null,
    tint = MaterialTheme.colorScheme.error,
    modifier = Modifier.size(ErrorIconSize),
  )
}
