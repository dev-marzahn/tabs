package dev.marzahn.tabs.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

internal fun Modifier.tabLeavesMultilineField(focus: FocusManager): Modifier = onPreviewKeyEvent { event ->
  if (event.wouldTypeATab) focus.moveFocus(FocusDirection.Next)
  event.wouldTypeATab
}

private val KeyEvent.wouldTypeATab: Boolean
  get() = key == Key.Tab && type == KeyEventType.KeyDown && !isShiftPressed
