package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.DrawableResource

@Composable
internal fun PickerField(
  label: String,
  value: String,
  trailingIcon: DrawableResource,
  isError: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  supportingText: String? = null,
) {
  Box(modifier = modifier) {
    ReadOnlyField(
      value = value,
      label = label,
      trailingIcon = fieldIcon(trailingIcon),
      enabled = false,
      isError = isError,
      supportingText = supportingText,
      textStyle = MaterialTheme.typography.bodyLarge.tabularFigures(),
      modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
  }
}
