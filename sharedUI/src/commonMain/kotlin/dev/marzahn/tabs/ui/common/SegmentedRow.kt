package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures

private const val DISABLED_ALPHA = 0.38f

internal class RowText(
  val label: String,
  val subtitle: String,
  val spoken: String? = null,
  val labelMaxLines: Int = 2,
  val hasTabularSubtitle: Boolean = false,
)

@Suppress("LongParameterList")
@Composable
internal fun SegmentedRow(
  text: RowText,
  shape: CornerBasedShape,
  leadingIcon: @Composable () -> Unit,
  interaction: RowInteraction = RowInteraction.None,
  colors: ListItemColors = segmentedRowColors(),
  labelStyle: TextStyle = MaterialTheme.typography.bodyLarge,
  belowSubtitle: @Composable () -> Unit = {},
  trailing: @Composable (() -> Unit)? = null,
) {
  val spacing = TabsTheme.spacing
  val presses = remember { MutableInteractionSource() }
  val movingShape = rememberMovingSegmentShape(shape, presses)
  SegmentedListItem(
    shapes = remember(movingShape) { sameInEveryState(movingShape) },
    modifier = Modifier
      .heightIn(min = TabsTheme.sizes.rowMinHeight)
      .fillMaxWidth()
      .clip(movingShape)
      .semantics { if (text.spoken != null) contentDescription = text.spoken }
      .respondingTo(interaction, presses, movingShape),
    enabled = interaction.isEnabled,
    leadingContent = { Box(Modifier.padding(end = spacing.extraSmall)) { leadingIcon() } },
    trailingContent = trailing,
    supportingContent = {
      Column {
        Text(
          text = text.subtitle,
          style = MaterialTheme.typography.bodyMedium.let { if (text.hasTabularSubtitle) it.tabularFigures() else it },
        )
        belowSubtitle()
      }
    },
    verticalAlignment = Alignment.CenterVertically,
    colors = colors,
    contentPadding = PaddingValues(horizontal = spacing.large, vertical = spacing.medium),
  ) {
    RowLabel(text.label, text.labelMaxLines, LocalContentColor.current, labelStyle)
  }
}

@Composable
internal fun segmentedRowColors(
  container: Color = TabsTheme.colors.rowContainer,
  label: Color = MaterialTheme.colorScheme.onSurface,
  subtitle: Color = MaterialTheme.colorScheme.onSurfaceVariant,
): ListItemColors = ListItemDefaults.segmentedColors(
  containerColor = container,
  contentColor = label,
  supportingContentColor = subtitle,
  disabledContainerColor = container,
  disabledContentColor = disabledRowContentColor(),
  disabledSupportingContentColor = subtitle,
)

@Composable
@ReadOnlyComposable
internal fun disabledRowContentColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)

private fun sameInEveryState(shape: Shape) = ListItemShapes(
  shape = shape,
  selectedShape = shape,
  pressedShape = shape,
  focusedShape = shape,
  hoveredShape = shape,
  draggedShape = shape,
)
