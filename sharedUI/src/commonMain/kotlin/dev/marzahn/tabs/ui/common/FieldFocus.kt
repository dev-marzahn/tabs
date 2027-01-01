package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

internal class FieldFocus {
  private val cursorRequester = FocusRequester()
  private val wholeFieldRequester = BringIntoViewRequester()
  private var takesCursorInTouchMode by mutableStateOf(false)
  val cursorModifier = Modifier
    .focusRequester(cursorRequester)
    .onFocusChanged { if (!it.hasFocus) takesCursorInTouchMode = false }
    .focusProperties { if (takesCursorInTouchMode) canFocus = true }
  val wholeFieldModifier = Modifier.bringIntoViewRequester(wholeFieldRequester)
  val modifier = wholeFieldModifier.then(cursorModifier)

  fun takeCursor() {
    takesCursorInTouchMode = true
    cursorRequester.requestFocus()
  }

  suspend fun bringIntoView() = wholeFieldRequester.bringIntoView()
}
