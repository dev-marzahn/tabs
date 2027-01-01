package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

internal fun Modifier.untouchableWhile(isUnderway: Boolean): Modifier =
  if (isUnderway) ignoreTouches() else this

private fun Modifier.ignoreTouches(): Modifier = pointerInput(Unit) {
  awaitPointerEventScope {
    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
  }
}
