package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun ReadOnlyField(
  value: String,
  label: String,
  trailingIcon: (@Composable () -> Unit)?,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isError: Boolean = false,
  supportingText: String? = null,
  textStyle: TextStyle = LocalTextStyle.current,
  interactionSource: MutableInteractionSource? = null,
  maxLines: Int = 1,
) {
  val colors = MaterialTheme.colorScheme
  FormTextField(
    value = value,
    onValueChange = {},
    label = FieldLabel(label),
    modifier = modifier,
    support = supportingText?.let { FieldSupport(it, isError) },
    isError = isError,
    end = trailingIcon?.let(FieldEnd::Icon),
    enabled = enabled,
    readOnly = true,
    maxLines = maxLines,
    textStyle = textStyle,
    colors = OutlinedTextFieldDefaults.colors(
      disabledTextColor = colors.onSurface,
      disabledBorderColor = if (isError) colors.error else colors.outline,
      disabledLabelColor = if (isError) colors.error else colors.onSurfaceVariant,
      disabledTrailingIconColor = colors.onSurfaceVariant,
    ),
    interactionSource = interactionSource,
  )
}

internal fun fieldIcon(
  icon: DrawableResource,
  contentDescription: String? = null,
  tint: Color? = null,
): @Composable () -> Unit = {
  Icon(painterResource(icon), contentDescription, tint = tint ?: LocalContentColor.current)
}
