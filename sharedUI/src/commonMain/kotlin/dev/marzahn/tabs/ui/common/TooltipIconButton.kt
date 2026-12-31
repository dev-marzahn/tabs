package dev.marzahn.tabs.ui.common

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TooltipIconButton(
  icon: DrawableResource,
  tooltip: String,
  onClick: () -> Unit,
  spokenLabel: String = tooltip,
  enabled: Boolean = true,
  contentColor: Color = LocalContentColor.current,
) {
  TooltipBox(
    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
    tooltip = { PlainTooltip { Text(tooltip) } },
    state = rememberTooltipState(),
  ) {
    IconButton(onClick, enabled = enabled, colors = IconButtonDefaults.iconButtonColors(contentColor = contentColor)) {
      Icon(painter = painterResource(icon), contentDescription = spokenLabel)
    }
  }
}
