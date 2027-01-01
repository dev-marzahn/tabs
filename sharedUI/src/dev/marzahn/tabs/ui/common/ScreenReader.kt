package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import kotlin.time.Duration.Companion.seconds

internal val TypingPause = 1.seconds

internal interface ScreenReader {
  val isExploringByTouch: Boolean

  fun moveToFocusedItem()

  fun announce(text: String)
}

@Composable
internal expect fun rememberScreenReader(): ScreenReader

internal fun Modifier.focusableWhileExploring(requester: FocusRequester, screenReader: ScreenReader): Modifier = this
  .focusRequester(requester)
  .focusProperties { if (screenReader.isExploringByTouch) canFocus = true }
