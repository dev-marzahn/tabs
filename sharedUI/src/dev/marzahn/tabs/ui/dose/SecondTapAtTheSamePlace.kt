package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import dev.marzahn.tabs.ui.navigation.awaitLastRelease

internal fun Modifier.ignoreSecondTapAtTheSamePlace(): Modifier = pointerInput(Unit) {
  var lastTap: PointerInputChange? = null
  awaitEachGesture {
    val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
    if (lastTap?.let { isSecondTap(it, down) } == true) down.consume()
    lastTap = awaitReleaseUnlessScrolled()
  }
}

private suspend fun AwaitPointerEventScope.awaitReleaseUnlessScrolled(): PointerInputChange? {
  var hasScrolled = false
  val release = awaitLastRelease(PointerEventPass.Final) { event ->
    if (event.changes.any { it.isMoveTakenByScroll }) hasScrolled = true
  }
  return release.takeUnless { hasScrolled }
}

private val PointerInputChange.isMoveTakenByScroll: Boolean
  get() = previousPressed && pressed && isConsumed

private fun AwaitPointerEventScope.isSecondTap(lastTap: PointerInputChange, down: PointerInputChange): Boolean {
  val isSoonAfter = down.uptimeMillis - lastTap.uptimeMillis < viewConfiguration.doubleTapTimeoutMillis
  return isSoonAfter && down.distanceTo(lastTap) < viewConfiguration.minimumTouchTargetSize.toSize().minDimension
}

private fun PointerInputChange.distanceTo(other: PointerInputChange): Float =
  (position - other.position).getDistance()
