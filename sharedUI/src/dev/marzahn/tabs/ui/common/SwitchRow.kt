package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource

@Composable
internal fun SwitchRow(
  label: String,
  subtitle: String,
  icon: DrawableResource,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  shape: CornerBasedShape,
  enabled: Boolean = true,
) {
  ActionRow(
    label = label,
    subtitle = subtitle,
    icon = icon,
    interaction = RowInteraction.Toggle(checked, enabled, onCheckedChange),
    shape = shape,
    trailing = {
      Switch(
        checked = checked,
        onCheckedChange = null,
        modifier = Modifier.padding(start = TabsTheme.spacing.extraSmall),
        enabled = enabled,
      )
    },
  )
}
