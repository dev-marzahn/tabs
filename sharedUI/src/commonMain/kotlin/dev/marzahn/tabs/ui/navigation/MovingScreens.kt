package dev.marzahn.tabs.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

@Composable
internal fun ScreensOf(navigator: TabsNavigator, entries: List<NavEntry<NavKey>>, modifier: Modifier = Modifier) =
  key(navigator.timesShownAtOnce) {
    val change = remember { ScreenChange(entries.last().contentKey) }
    MovingScreens(entries, navigator::pop, change, modifier.untouchableWhile(change.isUnderway))
  }

@Composable
internal fun <T : Any> MovingScreens(
  entries: List<NavEntry<T>>,
  onBack: () -> Unit,
  change: ScreenChange,
  modifier: Modifier = Modifier,
) {
  val motion = rememberScreenMotion()
  val stack = rememberScreenStack(entries.map { it.contentKey })
  val back = rememberNavigationEventState(NavigationEventInfo.None)
  NavigationBackHandler(back, isBackEnabled = stack.behind != null, onBackCompleted = onBack)
  val swipe = back.transitionState as? NavigationEventTransitionState.InProgress
  val transition = change.rememberTransitionTo(stack, swipe?.latestEvent?.progress)
  transition.AnimatedContent(
    modifier = modifier,
    transitionSpec = {
      when {
        swipe != null -> motion.followingTheFinger.at(stack.frontZIndex - 1)
        stack.isGoingBack -> motion.goingBack.at(stack.frontZIndex)
        else -> motion.opening.at(stack.frontZIndex)
      }
    },
  ) { key ->
    val entryInStack = entries.find { it.contentKey == key }
    val lifecycleOwner = rememberLifecycleOwner(
      when {
        entryInStack == null -> Lifecycle.State.CREATED
        change.isUnderway -> Lifecycle.State.STARTED
        else -> Lifecycle.State.RESUMED
      },
    )
    val swipedAway = if (motion.isOn) cornersWhileSwipedAway(isSwiping = swipe != null) else Modifier
    Box(swipedAway.background(MaterialTheme.colorScheme.surface), propagateMinConstraints = true) {
      CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
        entryInStack.keptWhileLeaving()?.Content()
      }
    }
  }
}

private fun ContentTransform.at(zIndex: Float) =
  ContentTransform(targetContentEnter, initialContentExit, zIndex, sizeTransform = null)

@Composable
private fun <T : Any> NavEntry<T>?.keptWhileLeaving(): NavEntry<T>? {
  var lastInStack by remember { mutableStateOf(this) }
  if (this != null) lastInStack = this
  return this ?: lastInStack
}

@Composable
internal fun <S : Any, P : Comparable<P>> MovingSteps(
  step: S,
  positionOf: (S) -> P,
  modifier: Modifier = Modifier,
  movement: PageMovement = remember { PageMovement() },
  keyOf: (S) -> Any = { it::class },
  content: @Composable (S) -> Unit,
) {
  val motion = rememberScreenMotion()
  val replacedAtOnce = if (motion.isOn) null else keyOf(step)
  key(replacedAtOnce) {
    AnimatedContent(
      targetState = step,
      modifier = modifier,
      transitionSpec = {
        if (positionOf(targetState) < positionOf(initialState)) motion.goingBack else motion.opening
      },
      contentKey = keyOf,
    ) { shownStep ->
      movement.Follow(this)
      content(shownStep)
    }
  }
}

@Composable
private fun AnimatedVisibilityScope.cornersWhileSwipedAway(isSwiping: Boolean): Modifier {
  val isLeaving = transition.targetState == EnterExitState.PostExit
  val isSwipedAway = remember(isLeaving) { isLeaving && isSwiping }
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
