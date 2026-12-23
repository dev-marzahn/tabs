package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun HeroBadge(icon: DrawableResource, shape: Shape, containerColor: Color, contentColor: Color) =
  IconBadge(icon, shape, containerColor, contentColor, TabsTheme.sizes.heroBadge, TabsTheme.sizes.heroIcon)

@Composable
internal fun FilledStatusCircle(containerColor: Color, contentColor: Color, icon: DrawableResource) =
  IconBadge(icon, CircleShape, containerColor, contentColor, TabsTheme.sizes.statusIcon, TabsTheme.sizes.statusGlyph)

@Composable
internal fun FirstLineIcon(icon: DrawableResource, size: Dp, tint: Color = LocalContentColor.current) = Icon(
  painter = painterResource(icon),
  contentDescription = null,
  modifier = Modifier.padding(top = TabsTheme.spacing.hairline).size(size),
  tint = tint,
)

@Suppress("LongParameterList")
@Composable
private fun IconBadge(
  icon: DrawableResource,
  shape: Shape,
  containerColor: Color,
  contentColor: Color,
  size: Dp,
  iconSize: Dp,
) {
  Box(Modifier.size(size).background(containerColor, shape), contentAlignment = Alignment.Center) {
    Icon(painterResource(icon), contentDescription = null, tint = contentColor, modifier = Modifier.size(iconSize))
  }
}
