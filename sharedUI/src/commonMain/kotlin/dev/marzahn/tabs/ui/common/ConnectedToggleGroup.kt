package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import dev.marzahn.tabs.ui.theme.TabsTheme

private const val DISABLED_SELECTION_ALPHA = 0.24f

internal enum class ToggleSegmentPosition {
  Leading,
  Middle,
  Trailing,
}

internal fun toggleSegmentPosition(index: Int, count: Int): ToggleSegmentPosition = when (index) {
  0 -> ToggleSegmentPosition.Leading
  count - 1 -> ToggleSegmentPosition.Trailing
  else -> ToggleSegmentPosition.Middle
}

@Composable
internal fun <T> ConnectedToggleGroup(
  options: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  enabled: Boolean,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) = ConnectedToggles(
  options = options,
  isSelected = { it == selected },
  onTap = onSelect,
  enabled = enabled,
  modifier = modifier.fillMaxWidth().selectableGroup(),
  optionModifier = { option ->
    Modifier.semantics {
      role = Role.RadioButton
      this.selected = option == selected
    }
  },
) { Text(text = label(it), textAlign = TextAlign.Center) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Suppress("LongParameterList")
@Composable
internal fun <T> ConnectedToggles(
  options: List<T>,
  isSelected: (T) -> Boolean,
  onTap: (T) -> Unit,
  enabled: Boolean,
  modifier: Modifier = Modifier,
  optionModifier: (T) -> Modifier = { Modifier },
  label: @Composable (T) -> Unit,
) {
  val spacing = TabsTheme.spacing
  val colors = ToggleButtonDefaults.colors(
    containerColor = TabsTheme.colors.toggleContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
    checkedContainerColor = MaterialTheme.colorScheme.primary,
    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
  )
  val selectedOptionColors = colors.copy(
    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = DISABLED_SELECTION_ALPHA),
    disabledContentColor = MaterialTheme.colorScheme.onSurface,
  )
  val padding = PaddingValues(horizontal = spacing.small, vertical = spacing.small)
  Row(
    modifier = modifier.height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(spacing.hairline),
  ) {
    options.forEachIndexed { index, option ->
      val shapes = when (toggleSegmentPosition(index, options.size)) {
        ToggleSegmentPosition.Leading -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        ToggleSegmentPosition.Middle -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        ToggleSegmentPosition.Trailing -> ButtonGroupDefaults.connectedTrailingButtonShapes()
      }
      ToggleButton(
        checked = isSelected(option),
        onCheckedChange = { onTap(option) },
        enabled = enabled,
        shapes = shapes,
        colors = if (isSelected(option)) selectedOptionColors else colors,
        contentPadding = padding,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .heightIn(min = TabsTheme.sizes.minTouchTarget)
          .then(optionModifier(option)),
      ) {
        label(option)
      }
    }
  }
}
