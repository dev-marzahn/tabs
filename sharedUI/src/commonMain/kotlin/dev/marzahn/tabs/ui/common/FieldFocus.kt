package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

internal class FieldFocus {
  private val cursorRequester = FocusRequester()
  private val wholeFieldRequester = BringIntoViewRequester()
  val cursorModifier = Modifier.focusRequester(cursorRequester)
  val wholeFieldModifier = Modifier.bringIntoViewRequester(wholeFieldRequester)
  val modifier = wholeFieldModifier.then(cursorModifier)

  fun takeCursor() {
    cursorRequester.requestFocus()
  }

  suspend fun bringIntoView() = wholeFieldRequester.bringIntoView()
}
