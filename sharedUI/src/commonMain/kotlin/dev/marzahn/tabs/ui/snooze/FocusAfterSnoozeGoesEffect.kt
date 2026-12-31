package dev.marzahn.tabs.ui.snooze

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.focus.FocusRequester
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.awaitLayoutIsReported

@Composable
internal fun FocusAfterSnoozeGoesEffect(
  isSnoozeShown: Boolean,
  nextFocus: FocusRequester,
  screenReader: ScreenReader,
  findItemUnderScreenReader: () -> ItemUnderScreenReader?,
) {
  val wasSnoozeShown = remember { mutableStateOf(false) }
  val itemBeforeSnoozeWent = remember(isSnoozeShown) {
    Snapshot.withoutReadObservation {
      if (wasSnoozeShown.value && !isSnoozeShown) findItemUnderScreenReader() else null
    }
  }
  SideEffect { wasSnoozeShown.value = isSnoozeShown }
  if (itemBeforeSnoozeWent != null) {
    LaunchedEffect(itemBeforeSnoozeWent) {
      awaitLayoutIsReported()
      if (!itemBeforeSnoozeWent.isStillUnderIt()) {
        nextFocus.requestFocus()
        screenReader.moveToFocusedItem()
      }
    }
  }
}
