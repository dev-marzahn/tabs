package dev.marzahn.tabs.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val OPENNESS_THRESHOLD = 0.0005f

@NonRestartableComposable
@Composable
internal fun FormPart(isShown: Boolean, modifier: Modifier = Modifier, part: @Composable () -> Unit) =
  FormPart(shown = Unit.takeIf { isShown }, modifier = modifier) { part() }

@NonRestartableComposable
@Composable
internal fun <T : Any> FormPart(
  shown: T?,
  modifier: Modifier = Modifier,
  keyOf: (T) -> Any = { it },
  part: @Composable (T) -> Unit,
) = MovingParts(listOfNotNull(shown), keyOf, PartPlacement.InEachOthersPlace, fastFade(), modifier, part)

@NonRestartableComposable
@Composable
internal fun <T : Any> FormPartList(
  shown: List<T>,
  keyOf: (T) -> Any,
  modifier: Modifier = Modifier,
  fadeOut: FiniteAnimationSpec<Float> = fastFade(),
  part: @Composable (T) -> Unit,
) = MovingParts(shown, keyOf, PartPlacement.OneBelowTheOther, fadeOut, modifier, part)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@NonRestartableComposable
@Composable
internal fun <T : Any> FormPartInTurn(shown: T, keyOf: (T) -> Any, part: @Composable (T) -> Unit) = MovingParts(
  shown = listOf(shown),
  keyOf = keyOf,
  placement = PartPlacement.InEachOthersPlaceInTurn,
  fadeOut = MaterialTheme.motionScheme.defaultEffectsSpec(),
  content = part,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
@ReadOnlyComposable
private fun fastFade(): FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.fastEffectsSpec()

private enum class PartPlacement { InEachOthersPlace, InEachOthersPlaceInTurn, OneBelowTheOther }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T : Any> MovingParts(
  shown: List<T>,
  keyOf: (T) -> Any,
  placement: PartPlacement,
  fadeOut: FiniteAnimationSpec<Float>,
  modifier: Modifier = Modifier,
  content: @Composable (T) -> Unit,
) {
  val motion = MaterialTheme.motionScheme
  val onScreen = remember { PartsOnScreen(shown, keyOf) }
  onScreen.show(shown, keyOf)
  val parts = onScreen.parts
  Layout(
    content = {
      parts.forEach { part ->
        key(part.key) {
          Box(if (part.isLeaving) OutOfReach else Modifier) { content(part.item) }
          LaunchedEffect(part, part.isLeaving) {
            part.move(motion, fadeOut) {
              if (placement == PartPlacement.InEachOthersPlaceInTurn) onScreen.awaitOthersFadedOut(part)
            }
            if (part.isLeaving) onScreen.remove(part)
          }
        }
      }
    },
    modifier = modifier,
  ) { measurables, constraints ->
    val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
    val openHeights = placeables.zip(parts) { placeable, part -> (placeable.height * part.openness.value).roundToInt() }
    val height = openHeights.sum().coerceAtLeast(0)
    layout(placeables.maxOfOrNull { it.width } ?: constraints.minWidth, height) {
      var top = 0
      placeables.forEachIndexed { index, placeable ->
        val visibleHeight = when (placement) {
          PartPlacement.InEachOthersPlace, PartPlacement.InEachOthersPlaceInTurn -> height
          PartPlacement.OneBelowTheOther -> openHeights[index].coerceAtLeast(0)
        }
        placeable.placeRelativeWithLayer(0, top, zIndex = if (parts[index].isLeaving) 0f else 1f) {
          alpha = parts[index].opacity.value.coerceIn(0f, 1f)
          clip = visibleHeight < placeable.height
          shape = topSlice(visibleHeight)
        }
        if (placement == PartPlacement.OneBelowTheOther) top += visibleHeight
      }
    }
  }
}

private val OutOfReach = Modifier.ignoresTaps().focusProperties { canFocus = false }.clearAndSetSemantics {}

private fun Modifier.ignoresTaps() = pointerInput(Unit) {
  awaitPointerEventScope {
    while (true) {
      awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (it.changedToDown()) it.consume() }
    }
  }
}

private fun topSlice(height: Int) = GenericShape { size, _ -> addRect(Rect(0f, 0f, size.width, height.toFloat())) }

private class Part<T : Any>(val key: Any, item: T, isOpen: Boolean) {
  var item by mutableStateOf(item)
  var isLeaving by mutableStateOf(false)
  val openness = Animatable(if (isOpen) 1f else 0f)
  val opacity = Animatable(if (isOpen) 1f else 0f)

  @OptIn(ExperimentalMaterial3ExpressiveApi::class)
  suspend fun move(
    motion: MotionScheme,
    fadeOut: FiniteAnimationSpec<Float>,
    awaitTurnToFade: suspend () -> Unit,
  ) = coroutineScope {
    val end = if (isLeaving) 0f else 1f
    val fade = if (isLeaving) fadeOut else motion.defaultEffectsSpec()
    launch { openness.animateTo(end, motion.defaultSpatialSpec<Float>().endingWithin(OPENNESS_THRESHOLD)) }
    launch {
      awaitTurnToFade()
      opacity.animateTo(end, fade)
    }
  }
}

private class PartsOnScreen<T : Any>(shownAtFirst: List<T>, keyOf: (T) -> Any) {
  var parts by mutableStateOf(shownAtFirst.map { Part(keyOf(it), it, isOpen = true) })
    private set

  fun show(items: List<T>, keyOf: (T) -> Any) {
    val merged = parts.toMutableList()
    var next = 0
    for (item in items) {
      val key = keyOf(item)
      val index = merged.indexOfFirst { it.key == key }
      if (index < 0) {
        merged.add(next, Part(key, item, isOpen = false))
        next++
      } else {
        merged[index].item = item
        next = index + 1
      }
    }
    val shownKeys = items.mapTo(mutableSetOf(), keyOf)
    merged.forEach { it.isLeaving = it.key !in shownKeys }
    parts = merged
  }

  fun remove(part: Part<T>) {
    parts = parts - part
  }

  suspend fun awaitOthersFadedOut(part: Part<T>) {
    snapshotFlow { parts.none { it !== part && it.isLeaving && it.opacity.value > 0f } }.first { it }
  }
}
