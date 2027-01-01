package dev.marzahn.tabs.ui.common

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun HeroBadge(icon: DrawableResource, shape: Shape, tone: BadgeTone, modifier: Modifier = Modifier) =
  IconBadge(
    icon = icon,
    shape = shape,
    containerColor = tone.containerColor(MaterialTheme.colorScheme),
    contentColor = tone.contentColor(MaterialTheme.colorScheme),
    size = TabsTheme.sizes.heroBadge,
    iconSize = TabsTheme.sizes.heroIcon,
    modifier = modifier,
  )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MedicationBadge(tone: BadgeTone, modifier: Modifier = Modifier) =
  HeroBadge(Res.drawable.ic_medication, MaterialShapes.Pill.toShape(), tone, modifier)

@Composable
internal fun FilledStatusCircle(containerColor: Color, contentColor: Color, icon: DrawableResource) =
  IconBadge(icon, CircleShape, containerColor, contentColor, TabsTheme.sizes.statusIcon, TabsTheme.sizes.statusGlyph)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NeutralStatusCircle(icon: DrawableResource) {
  val colors = MaterialTheme.colorScheme
  Crossfade(
    targetState = icon,
    modifier = Modifier.background(BadgeTone.Neutral.containerColor(colors), CircleShape),
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
  ) { shown ->
    FilledStatusCircle(Color.Transparent, BadgeTone.Neutral.contentColor(colors), shown)
  }
}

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
  modifier: Modifier = Modifier,
) {
  Box(modifier.size(size).background(containerColor, shape), contentAlignment = Alignment.Center) {
    Icon(painterResource(icon), contentDescription = null, tint = contentColor, modifier = Modifier.size(iconSize))
  }
}
