package dev.marzahn.tabs.ui.common

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TabsIconButton(
  icon: DrawableResource,
  label: String,
  onClick: () -> Unit,
  style: TabsIconButtonStyle,
  enabled: Boolean = true,
) {
  IconButton(
    onClick = onClick,
    shapes = IconButtonDefaults.shapes(),
    enabled = enabled,
    colors = style.colors,
  ) {
    Icon(painterResource(icon), contentDescription = label)
  }
}
