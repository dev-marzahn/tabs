package dev.marzahn.tabs.ui.snooze

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import dev.marzahn.tabs.ui.common.InFrontEffect
import dev.marzahn.tabs.ui.common.MessageDialog
import dev.marzahn.tabs.ui.common.SnackbarLayers
import dev.marzahn.tabs.ui.common.showPassingSnackbar
import dev.marzahn.tabs.ui.common.showUntilClosed
import kotlinx.coroutines.flow.first

@Composable
internal fun SnoozeNoticeEffect(
  unread: List<SnoozeNotice>,
  is24Hour: Boolean,
  snackbars: SnackbarLayers,
  returnFocus: suspend () -> Unit,
  onAcknowledge: (SnoozeNotice) -> Unit,
) {
  val focusReturn = remember { FocusReturn() }
  val notice = unread.nextToShow()
  val message = notice?.let { snoozeMessage(it.result, is24Hour) }
  if (message !is SnoozeMessage.Dialog && focusReturn.isDueFor(unread)) {
    InFrontEffect(unread) {
      returnFocus()
      focusReturn.onReturnedFor(unread)
    }
  }
  if (notice == null || message == null) return
  key(notice) {
    when (message) {
      is SnoozeMessage.PassingSnackbar -> InFrontEffect(message.text) { lifecycle ->
        focusReturn.awaitFor(notice)
        snackbars.front.showPassingSnackbar(message.text, lifecycle) { onAcknowledge(notice) }
      }
      is SnoozeMessage.SnackbarUntilClosed -> InFrontEffect(message.text) {
        focusReturn.awaitFor(notice)
        snackbars.behind.showUntilClosed(message.text)
        onAcknowledge(notice)
      }
      is SnoozeMessage.Dialog -> DialogOnceInFront(message) {
        focusReturn.onDialogClosed()
        onAcknowledge(notice)
      }
    }
  }
}

private class FocusReturn {
  private var returnedFor by mutableStateOf(emptyList<SnoozeNotice>())
  private var isDueAfterDialog by mutableStateOf(false)

  fun isDueFor(unread: List<SnoozeNotice>) = isDueAfterDialog || !returnedFor.containsAll(unread)

  fun onDialogClosed() {
    isDueAfterDialog = true
  }

  fun onReturnedFor(unread: List<SnoozeNotice>) {
    returnedFor = unread
    isDueAfterDialog = false
  }

  suspend fun awaitFor(notice: SnoozeNotice) {
    snapshotFlow { isDueFor(listOf(notice)) }.first { isDue -> !isDue }
  }
}

@Composable
private fun DialogOnceInFront(message: SnoozeMessage.Dialog, onClose: () -> Unit) {
  var hasBeenInFront by remember { mutableStateOf(false) }
  InFrontEffect(message.title) { hasBeenInFront = true }
  if (hasBeenInFront) MessageDialog(message.title, message.paragraphs, onClose)
}
