package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.DrawableResource

@Composable
internal fun ActionRow(
  label: String,
  subtitle: String,
  icon: DrawableResource,
  interaction: RowInteraction,
  trailing: @Composable (() -> Unit)? = null,
  shape: CornerBasedShape = segmentedItemShape(index = 0, count = 1),
) {
  SegmentedRow(
    text = RowText(label, subtitle, labelMaxLines = Int.MAX_VALUE),
    shape = shape,
    leadingIcon = { ActionIcon(icon, interaction.isEnabled) },
    interaction = interaction,
    trailing = trailing,
  )
}

@Composable
internal fun ActionIcon(icon: DrawableResource, enabled: Boolean = true) {
  val colors = MaterialTheme.colorScheme
  FilledStatusCircle(
    containerColor = if (enabled) colors.primaryContainer else colors.surfaceContainerHighest,
    contentColor = if (enabled) colors.onPrimaryContainer else disabledRowContentColor(),
    icon = icon,
  )
}
