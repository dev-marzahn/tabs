package dev.marzahn.tabs.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.unveilIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import dev.marzahn.tabs.ui.common.defaultSpatialPixelSpec

private const val WINDOW_WIDTHS_PER_SHIFT = 4
private const val SWIPE_MILLIS = 300
private const val SWIPED_SCALE = 0.9f
private const val SCRIM_ALPHA = 0.32f

private val Still = EnterTransition.None togetherWithoutResizing ExitTransition.None

@Immutable
internal class ScreenMove(val ofPage: ContentTransform, val ofContent: ContentTransform) {
  val asOne = ofPage.targetContentEnter + ofContent.targetContentEnter togetherWithoutResizing
    ofPage.initialContentExit + ofContent.initialContentExit
}

@Immutable
internal class ScreenMotion private constructor(
  val opening: ScreenMove,
  val goingBack: ScreenMove,
  val followingTheFinger: ScreenMove,
  val isOn: Boolean,
) {
  companion object {
    val Off = with(ScreenMove(ofPage = Still, ofContent = Still)) {
      ScreenMotion(opening = this, goingBack = this, followingTheFinger = this, isOn = false)
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    fun on(scheme: MotionScheme, layoutDirection: LayoutDirection, scrim: Color): ScreenMotion {
      val towardsEnd = if (layoutDirection == LayoutDirection.Ltr) 1 else -1
      return ScreenMotion(
        opening = scheme.shift(from = towardsEnd),
        goingBack = scheme.shift(from = -towardsEnd),
        followingTheFinger = ScreenMove(
          ofPage = unveilIn(followFinger(), scrim.copy(alpha = SCRIM_ALPHA)) togetherWithoutResizing
            slideOutHorizontally(followFinger()) { width -> towardsEnd * width } +
            scaleOut(followFinger(), SWIPED_SCALE),
          ofContent = Still,
        ),
        isOn = true,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberScreenMotion(): ScreenMotion {
  val scheme = MaterialTheme.motionScheme
  val layoutDirection = LocalLayoutDirection.current
  val scrim = MaterialTheme.colorScheme.scrim
  val areAnimationsOff = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor == 0f
  return remember(scheme, layoutDirection, scrim, areAnimationsOff) {
    if (areAnimationsOff) ScreenMotion.Off else ScreenMotion.on(scheme, layoutDirection, scrim)
  }
}

internal fun <T> followFinger(): FiniteAnimationSpec<T> = tween(SWIPE_MILLIS, easing = LinearEasing)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun MotionScheme.shift(from: Int): ScreenMove {
  val slide = defaultSpatialPixelSpec()
  return ScreenMove(
    ofPage = fadeIn(defaultEffectsSpec()) togetherWithoutResizing fadeOut(fastEffectsSpec()),
    ofContent = slideInHorizontally(slide) { width -> from * width / WINDOW_WIDTHS_PER_SHIFT } togetherWithoutResizing
      slideOutHorizontally(slide) { width -> -from * width / WINDOW_WIDTHS_PER_SHIFT },
  )
}

private infix fun EnterTransition.togetherWithoutResizing(exit: ExitTransition) =
  ContentTransform(this, exit, sizeTransform = null)
