package dev.marzahn.tabs.ui.common

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_check
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.resources.ic_home_minus
import dev.marzahn.tabs.ui.resources.ic_home_pill
import dev.marzahn.tabs.ui.resources.ic_home_pill_outline
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val DashLength = 4.dp
private val DashGap = 3.dp
private val MissedSymbolSize = 22.dp
private val NoFill = { colors: ColorScheme -> colors.surfaceContainer.copy(alpha = 0f) }

internal enum class DoseMark(
  val symbol: DrawableResource,
  val fill: (ColorScheme) -> Color,
  val symbolColor: (ColorScheme) -> Color = ColorScheme::onSurfaceVariant,
  val border: MarkBorder = MarkBorder.None,
) {
  Due(Res.drawable.ic_home_pill, ColorScheme::primary, ColorScheme::onPrimary),
  Taken(Res.drawable.ic_home_check, ColorScheme::secondaryContainer, ColorScheme::onSecondaryContainer),
  Skipped(Res.drawable.ic_home_minus, NoFill, border = MarkBorder.Dashed),
  Missed(Res.drawable.ic_home_clock, NoFill, border = MarkBorder.Solid),
  Coming(Res.drawable.ic_home_pill_outline, ColorScheme::surfaceContainerHighest),
}

internal enum class MarkBorder { None, Solid, Dashed }

@Composable
internal fun DoseStatusIcon(mark: DoseMark) = updateTransition(mark, label = "mark").DoseStatusIcon()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Transition<DoseMark>.DoseStatusIcon() {
  val motion = MaterialTheme.motionScheme
  val colors = MaterialTheme.colorScheme
  val roundness = animateFloat({ motion.defaultSpatialSpec() }, label = "roundness") { mark ->
    if (mark == DoseMark.Due) 0f else 1f
  }
  val fill by animateColor({ motion.defaultEffectsSpec() }, label = "fill") { mark -> mark.fill(colors) }
  val outline = remember(roundness) { cookieToCircle(roundness) }
  Crossfade(
    modifier = Modifier.size(TabsTheme.sizes.statusIcon).background(fill, outline),
    animationSpec = motion.defaultEffectsSpec(),
  ) { shown ->
    MarkSymbol(shown, outline)
  }
}

@Composable
private fun MarkSymbol(mark: DoseMark, outline: Shape) {
  val colors = MaterialTheme.colorScheme
  val borderWidth = TabsTheme.sizes.skippedStrokeWidth
  Box(
    modifier = Modifier.fillMaxSize().drawBehind { drawBorder(mark.border, outline, colors.outline, borderWidth) },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(mark.symbol),
      contentDescription = null,
      modifier = Modifier.size(if (mark == DoseMark.Missed) MissedSymbolSize else TabsTheme.sizes.statusGlyph),
      tint = mark.symbolColor(colors),
    )
  }
}

private fun DrawScope.drawBorder(border: MarkBorder, shape: Shape, color: Color, width: Dp) {
  val dashes = when (border) {
    MarkBorder.None -> return
    MarkBorder.Solid -> null
    MarkBorder.Dashed -> PathEffect.dashPathEffect(floatArrayOf(DashLength.toPx(), DashGap.toPx()))
  }
  inset(width.toPx() / 2) {
    drawOutline(
      outline = shape.createOutline(size, layoutDirection, this),
      color = color,
      style = Stroke(width.toPx(), pathEffect = dashes),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val CookieToCircle by lazy { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Circle) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun cookieToCircle(roundness: State<Float>): Shape = GenericShape { size, _ ->
  addPath(CookieToCircle.toPath(roundness.value))
  transform(Matrix().apply { scale(size.width, size.height) })
}
