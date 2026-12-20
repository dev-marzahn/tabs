package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun PickerField(
  label: String,
  value: String,
  trailingIcon: DrawableResource,
  isError: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  supportingText: (@Composable () -> Unit)? = null,
) {
  val colors = MaterialTheme.colorScheme
  val labelColor = if (isError) colors.error else colors.onSurfaceVariant
  Box(modifier = modifier) {
    OutlinedTextField(
      value = value,
      onValueChange = {},
      readOnly = true,
      enabled = false,
      singleLine = true,
      isError = isError,
      shape = MaterialTheme.shapes.extraSmall,
      label = { Text(text = label) },
      trailingIcon = {
        Icon(painter = painterResource(trailingIcon), contentDescription = null)
      },
      supportingText = supportingText,
      textStyle = MaterialTheme.typography.bodyLarge.tabularFigures(),
      colors = OutlinedTextFieldDefaults.colors(
        disabledTextColor = colors.onSurface,
        disabledBorderColor = if (isError) colors.error else colors.outline,
        disabledLabelColor = labelColor,
        disabledTrailingIconColor = colors.onSurfaceVariant,
        disabledSupportingTextColor = labelColor,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick),
    )
  }
}
