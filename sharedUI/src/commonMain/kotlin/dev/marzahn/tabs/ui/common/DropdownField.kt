package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> DropdownField(
  value: String,
  label: String,
  options: List<T>,
  optionLabel: @Composable (T) -> String,
  onSelect: (T) -> Unit,
  isError: Boolean,
  supportingText: String?,
  modifier: Modifier = Modifier,
  fieldModifier: Modifier = Modifier,
  canOpen: Boolean = true,
  textStyle: TextStyle = LocalTextStyle.current,
  optionPadding: PaddingValues = MenuDefaults.DropdownMenuItemContentPadding,
) {
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = it && canOpen },
    modifier = modifier.fillMaxWidth(),
  ) {
    ReadOnlyField(
      value = value,
      label = label,
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      isError = isError,
      supportingText = supportingText,
      textStyle = textStyle,
      modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).then(fieldModifier),
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      options.forEach { option ->
        DropdownMenuItem(
          text = { Text(optionLabel(option)) },
          onClick = {
            onSelect(option)
            expanded = false
          },
          contentPadding = optionPadding,
        )
      }
    }
  }
}
