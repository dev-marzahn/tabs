package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.rememberScreenReader

@Composable
internal fun SheetTitle(
  text: String,
  isSnoozeShown: Boolean,
  modifier: Modifier = Modifier,
  screenReader: ScreenReader = rememberScreenReader(),
  findItemUnderScreenReader: () -> ItemUnderScreenReader? = rememberFindItemUnderScreenReader(),
) {
  val title = remember { FocusRequester() }
  val itemBeforeSnoozeWent = remember(isSnoozeShown) {
    if (isSnoozeShown) null else Snapshot.withoutReadObservation { findItemUnderScreenReader() }
  }
  if (itemBeforeSnoozeWent != null) {
    LaunchedEffect(itemBeforeSnoozeWent) {
      awaitLayoutIsReported()
      if (!itemBeforeSnoozeWent.isStillUnderIt()) {
        title.requestFocus()
        screenReader.moveToFocusedItem()
      }
    }
  }
  Text(
    text = text,
    modifier = modifier
      .focusRequester(title)
      .focusProperties { canFocus = screenReader.isExploringByTouch }
      .focusable(),
    color = MaterialTheme.colorScheme.onSurface,
    style = MaterialTheme.typography.headlineSmall,
  )
}
