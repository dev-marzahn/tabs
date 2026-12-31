package dev.marzahn.tabs.ui.backup

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.FieldFocus
import dev.marzahn.tabs.ui.common.RetainedLaunchedEffect
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.rememberScreenReader

internal class FieldError(val field: FieldFocus, val text: String)

@Composable
internal fun FieldErrorsEffect(
  refusals: Int,
  errorsInFieldOrder: List<FieldError>,
  screenReader: ScreenReader = rememberScreenReader(),
) {
  RetainedLaunchedEffect(refusals) {
    val firstField = errorsInFieldOrder.firstOrNull()?.field ?: return@RetainedLaunchedEffect
    firstField.takeCursor()
    if (screenReader.isExploringByTouch) {
      firstField.bringIntoView()
      screenReader.moveToFocusedItem()
    }
    screenReader.announce(errorsInFieldOrder.joinToString(" ") { it.text })
  }
}
