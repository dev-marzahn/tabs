package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
) {
  val shape = segmentedItemShape(index = 0, count = 1)
  val colors = MaterialTheme.colorScheme
  val disabledColor = colors.onSurface.copy(alpha = DISABLED_ALPHA)
  MedicationRowCard(
    label = label,
    labelColor = if (enabled) colors.onSurface else disabledColor,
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
    modifier = Modifier
      .clip(shape)
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
  )
}
