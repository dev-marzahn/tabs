package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import org.jetbrains.compose.resources.DrawableResource

private const val DISABLED_ALPHA = 0.38f

@Composable
internal fun ActionRow(
  label: String,
  subtitle: String,
  icon: DrawableResource,
  enabled: Boolean,
  onClick: () -> Unit,
  shape: Shape = segmentedItemShape(index = 0, count = 1),
) {
  val interaction = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
  SingleRowCard(label, subtitle, icon, interaction, enabled, shape)
}

@Composable
internal fun SingleRowCard(
  label: String,
  subtitle: String,
  icon: DrawableResource,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  shape: Shape = segmentedItemShape(index = 0, count = 1),
  trailing: @Composable () -> Unit = {},
) {
  val colors = MaterialTheme.colorScheme
  val disabledColor = colors.onSurface.copy(alpha = DISABLED_ALPHA)
  MedicationRowCard(
    label = label,
    labelColor = if (enabled) colors.onSurface else disabledColor,
    labelMaxLines = Int.MAX_VALUE,
    subtitle = subtitle,
    subtitleMaxLines = Int.MAX_VALUE,
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = if (enabled) colors.primaryContainer else colors.surfaceContainerHighest,
        contentColor = if (enabled) colors.onPrimaryContainer else disabledColor,
        icon = icon,
      )
    },
    trailing = trailing,
    modifier = Modifier.clip(shape).then(modifier),
  )
}
