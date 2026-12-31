package dev.marzahn.tabs.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

@Composable
internal fun ScreensOf(navigator: TabsNavigator, entries: List<NavEntry<NavKey>>, modifier: Modifier = Modifier) =
  key(navigator.timesShownAtOnce) {
    val movement = remember { PageMovement() }
    MovingScreens(entries, navigator::pop, movement, modifier.untouchableDuring(movement))
  }

@Composable
internal fun <T : Any> MovingScreens(
  entries: List<NavEntry<T>>,
  onBack: () -> Unit,
  movement: PageMovement,
  modifier: Modifier = Modifier,
) {
  val motion = rememberScreenMotion()
  val movingPage = remember(motion, movement) {
    NavEntryDecorator<T> { entry ->
      val scope = LocalNavAnimatedContentScope.current
      movement.Follow(scope)
      val swipedAway = if (motion.isOn) scope.cornersWhileSwipedAway() else Modifier
      Box(swipedAway.background(MaterialTheme.colorScheme.surface), propagateMinConstraints = true) { entry.Content() }
    }
  }
  NavDisplay(
    entries = rememberDecoratedNavEntries(entries, listOf(movingPage)),
    modifier = modifier,
    transitionSpec = { motion.opening },
    popTransitionSpec = { motion.goingBack },
    predictivePopTransitionSpec = { motion.followingTheFinger },
    onBack = onBack,
  )
}

@Composable
internal fun <S : Any> MovingSteps(
  step: S,
  positionOf: (S) -> Int,
  movement: PageMovement,
  modifier: Modifier = Modifier,
  content: @Composable (S) -> Unit,
) {
  val motion = rememberScreenMotion()
  AnimatedContent(
    targetState = step,
    modifier = modifier,
    transitionSpec = {
      if (positionOf(targetState) < positionOf(initialState)) motion.goingBack else motion.opening
    },
    contentKey = { it::class },
  ) { shownStep ->
    movement.Follow(this)
    content(shownStep)
  }
}

@Composable
private fun AnimatedVisibilityScope.cornersWhileSwipedAway(): Modifier {
  val back = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
  val isLeaving = transition.targetState == EnterExitState.PostExit
  val isSwipedAway = remember(isLeaving) {
    isLeaving && back.transitionState.value is NavigationEventTransitionState.InProgress
  }
  return if (isSwipedAway) cornersFollowingTheFinger() else Modifier
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnimatedVisibilityScope.cornersFollowingTheFinger(
  corners: CornerBasedShape = MaterialTheme.shapes.extraLargeIncreased,
): Modifier {
  val roundness by transition.animateFloat({ followFinger() }, label = "roundness") { state ->
    if (state == EnterExitState.PostExit) 1f else 0f
  }
  return Modifier.graphicsLayer {
    shape = RoundedCornerShape(corners.topStart.toPx(size, this) * roundness)
    clip = true
  }
}
