package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

internal class FieldFocus {
  private val cursor = FocusRequester()
  private val wholeField = BringIntoViewRequester()
  val modifier = Modifier.bringIntoViewRequester(wholeField).focusRequester(cursor)

  fun takeCursor() {
    cursor.requestFocus()
  }

  suspend fun bringIntoView() = wholeField.bringIntoView()
}
