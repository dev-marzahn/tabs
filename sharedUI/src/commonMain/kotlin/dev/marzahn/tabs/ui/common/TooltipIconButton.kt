package dev.marzahn.tabs.ui.common

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.DrawableResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TooltipIconButton(
  icon: DrawableResource,
  tooltip: String,
  onClick: () -> Unit,
  style: TabsIconButtonStyle,
  spokenLabel: String = tooltip,
  enabled: Boolean = true,
) {
  TooltipBox(
    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
    tooltip = { PlainTooltip { Text(tooltip) } },
    state = rememberTooltipState(),
  ) {
    TabsIconButton(icon, spokenLabel, onClick, style, enabled = enabled)
  }
}
