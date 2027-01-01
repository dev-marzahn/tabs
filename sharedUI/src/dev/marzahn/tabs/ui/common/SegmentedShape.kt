package dev.marzahn.tabs.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
@ReadOnlyComposable
fun segmentedItemShape(index: Int, count: Int): CornerBasedShape {
  val outer = MaterialTheme.shapes.largeIncreased
  val inner = MaterialTheme.shapes.extraSmall
  return when {
    count <= 1 -> outer
    index == 0 -> outer.copy(bottomStart = inner.bottomStart, bottomEnd = inner.bottomEnd)
    index == count - 1 -> outer.copy(topStart = inner.topStart, topEnd = inner.topEnd)
    else -> inner
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberPressableSegmentShape(atRest: CornerBasedShape): PressableSegmentShape {
  val presses = remember { MutableInteractionSource() }
  val isPressed by presses.collectIsPressedAsState()
  val shape = rememberMovingSegmentShape(if (isPressed) MaterialTheme.shapes.largeIncreased else atRest)
  return remember(presses, shape) { PressableSegmentShape(presses, shape) }
}

@Composable
internal fun rememberMovingSegmentShape(target: CornerBasedShape): Shape {
  val top = animateCorner(target.topStart)
  val bottom = animateCorner(target.bottomStart)
  return remember(top, bottom) { MovingSegmentShape(top, bottom) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun animateCorner(corner: CornerSize): State<Float> = animateFloatAsState(
  targetValue = corner.toPx(Size.Zero, LocalDensity.current),
  animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
)

internal class PressableSegmentShape(val presses: MutableInteractionSource, shape: Shape) : Shape by shape

private class MovingSegmentShape(private val top: State<Float>, private val bottom: State<Float>) : Shape {
  override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
    val topCorner = top.value.coerceAtLeast(0f)
    val bottomCorner = bottom.value.coerceAtLeast(0f)
    return RoundedCornerShape(topCorner, topCorner, bottomCorner, bottomCorner)
      .createOutline(size, layoutDirection, density)
  }
}
