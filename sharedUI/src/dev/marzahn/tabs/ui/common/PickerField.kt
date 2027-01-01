package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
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
  val inputModeManager = LocalInputModeManager.current
  Box(modifier) {
    PressableField(
      label = label,
      value = value,
      support = supportingText?.let { FieldSupport(it, isError) },
      onClick = onClick,
      modifier = Modifier.focusProperties { canFocus = inputModeManager.inputMode == InputMode.Keyboard },
      textStyle = MaterialTheme.typography.bodyLarge.tabularFigures(),
      trailingIcon = fieldIcon(trailingIcon),
      maxLines = Int.MAX_VALUE,
      isError = isError,
    )
  }
}
