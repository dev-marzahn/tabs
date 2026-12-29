package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource

@Composable
internal fun SwitchRow(
  label: String,
  subtitle: String,
  icon: DrawableResource,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  shape: Shape,
  enabled: Boolean = true,
) {
  val interaction = Modifier.toggleable(
    value = checked,
    enabled = enabled,
    role = Role.Switch,
    onValueChange = onCheckedChange,
  )
  SingleRowCard(label, subtitle, icon, interaction, enabled, shape) {
    Switch(
      checked = checked,
      onCheckedChange = null,
      modifier = Modifier.padding(start = TabsTheme.spacing.large),
      enabled = enabled,
    )
  }
}
