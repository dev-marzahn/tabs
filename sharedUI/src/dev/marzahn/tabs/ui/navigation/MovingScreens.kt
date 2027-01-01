package dev.marzahn.tabs.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
  val move = when {
    swipe != null -> motion.followingTheFinger
    stack.isGoingBack -> motion.goingBack
    else -> motion.opening
  }
  transition.AnimatedContent(
    modifier = modifier,
    transitionSpec = { move.ofPage.at(if (swipe != null) stack.frontZIndex - 1 else stack.frontZIndex) },
  ) { key ->
    val entryInStack = entries.find { it.contentKey == key }
    val lifecycleOwner = rememberLifecycleOwner(
      when {
        entryInStack == null -> Lifecycle.State.CREATED
        change.isUnderway -> Lifecycle.State.STARTED
        else -> Lifecycle.State.RESUMED
      },
    )
    val corners =
      if (motion.isOn) Modifier.roundedWhileSwipedAway(this.transition, isSwiping = swipe != null) else Modifier
    val page = corners.background(MaterialTheme.colorScheme.surface)
    Box(page.contentMoving(this, move.ofContent), propagateMinConstraints = true) {
      CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
        entryInStack.keptWhileLeaving()?.Content()
      }
    }
  }
}

@Composable
private fun Modifier.contentMoving(screen: AnimatedVisibilityScope, move: ContentTransform): Modifier {
  val isLeaving = screen.transition.targetState == EnterExitState.PostExit
  val enter = remember { move.targetContentEnter }
  val exit = remember(isLeaving) { if (isLeaving) move.initialContentExit else ExitTransition.None }
  return with(screen) { animateEnterExit(enter, exit) }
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
        val move = if (positionOf(targetState) < positionOf(initialState)) motion.goingBack else motion.opening
        move.asOne
      },
      contentKey = keyOf,
    ) { shownStep ->
      movement.Follow(this)
      content(shownStep)
    }
  }
}

@Composable
private fun Modifier.roundedWhileSwipedAway(screen: Transition<EnterExitState>, isSwiping: Boolean): Modifier {
  val isLeaving = screen.targetState == EnterExitState.PostExit
  val isSwipedAway = remember(isLeaving) { isLeaving && isSwiping }
  return if (isSwipedAway) roundedFollowingTheFinger(screen) else this
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Modifier.roundedFollowingTheFinger(screen: Transition<EnterExitState>): Modifier {
  val corners = MaterialTheme.shapes.extraLargeIncreased
  val roundness by screen.animateFloat({ followFinger() }, label = "roundness") { state ->
    if (state == EnterExitState.PostExit) 1f else 0f
  }
  return graphicsLayer {
    shape = RoundedCornerShape(corners.topStart.toPx(size, this) * roundness)
    clip = true
  }
}
