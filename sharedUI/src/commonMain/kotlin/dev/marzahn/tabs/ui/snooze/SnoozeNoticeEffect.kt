package dev.marzahn.tabs.ui.snooze

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import dev.marzahn.tabs.ui.common.InFrontEffect
import dev.marzahn.tabs.ui.common.MessageDialog
import dev.marzahn.tabs.ui.common.showPassingSnackbar
import dev.marzahn.tabs.ui.common.showUntilClosed
import kotlinx.coroutines.launch

@Composable
internal fun SnoozeNoticeEffect(
  notice: SnoozeNotice?,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  returnFocus: suspend () -> Unit,
  onAcknowledge: (SnoozeNotice) -> Unit,
) {
  val scope = rememberCoroutineScope()
  if (notice == null) return
  key(notice) {
    when (val message = snoozeMessage(notice.result, is24Hour)) {
      is SnoozeMessage.PassingSnackbar -> InFrontEffect(message.text) { lifecycle ->
        returnFocus()
        snackbarHostState.showPassingSnackbar(message.text, lifecycle) { onAcknowledge(notice) }
      }
      is SnoozeMessage.SnackbarUntilClosed -> InFrontEffect(message.text) {
        returnFocus()
        snackbarHostState.showUntilClosed(message.text)
        onAcknowledge(notice)
      }
      is SnoozeMessage.Dialog -> MessageDialog(
        title = message.title,
        paragraphs = message.paragraphs,
        onClose = {
          onAcknowledge(notice)
          scope.launch { returnFocus() }
        },
      )
    }
  }
}
