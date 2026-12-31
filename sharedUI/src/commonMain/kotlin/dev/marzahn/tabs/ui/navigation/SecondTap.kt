package dev.marzahn.tabs.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation3.runtime.NavKey

private val NavKey.hasButtonsWhereAClosedScreenHadThem: Boolean
  get() = this is Home || this is Stock || this is EditMedication

internal fun Modifier.keepSecondTapFromScreenBehind(backStack: List<NavKey>): Modifier =
  pointerInput(backStack) {
    var lastTap: Tap? = null
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
      val screenInFront = backStack.last()
      val closedScreenMeant = lastTap
        ?.takeIf { screenInFront.hasButtonsWhereAClosedScreenHadThem }
        ?.takeIf { down.uptimeMillis - it.endedAtMillis < viewConfiguration.doubleTapTimeoutMillis }
        ?.screen
        ?.takeIf { it !in backStack }
      if (closedScreenMeant != null) down.consume()
      lastTap = Tap(screen = closedScreenMeant ?: screenInFront, endedAtMillis = awaitGestureEnd())
    }
  }

private data class Tap(val screen: NavKey, val endedAtMillis: Long)

private suspend fun AwaitPointerEventScope.awaitGestureEnd(): Long {
  while (true) {
    val event = awaitPointerEvent(PointerEventPass.Initial)
    if (event.changes.none { it.pressed }) return event.changes.maxOf { it.uptimeMillis }
  }
}
