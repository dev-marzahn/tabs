package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import kotlin.time.Duration.Companion.seconds

internal val LongestWaitForScreenReader = 2.seconds
private const val FRAMES_UNTIL_LAYOUT_IS_REPORTED = 2

internal fun interface ItemUnderScreenReader {
  fun isStillUnderIt(): Boolean
}

@Composable
internal expect fun rememberFindItemUnderScreenReader(): () -> ItemUnderScreenReader?

internal suspend fun ItemUnderScreenReader.awaitScreenReaderLeaves() = awaitScreenReader { !isStillUnderIt() }

internal suspend fun ScreenReader.moveOnceLanded(
  findItemUnderIt: () -> ItemUnderScreenReader?,
  requestFocus: suspend () -> Unit,
) {
  if (!isExploringByTouch) return
  awaitScreenReader { findItemUnderIt() != null }
  requestFocus()
  moveToFocusedItem()
}

internal suspend fun awaitLayoutIsReported() = repeat(FRAMES_UNTIL_LAYOUT_IS_REPORTED) { withFrameNanos {} }

private suspend fun awaitScreenReader(isThere: () -> Boolean) {
  var now = withFrameNanos { it }
  val giveUpAt = now + LongestWaitForScreenReader.inWholeNanoseconds
  while (!isThere() && now < giveUpAt) now = withFrameNanos { it }
}
