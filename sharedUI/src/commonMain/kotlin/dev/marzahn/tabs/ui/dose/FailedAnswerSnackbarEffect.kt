package dev.marzahn.tabs.ui.dose

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import dev.marzahn.tabs.ui.common.InFrontEffect
import dev.marzahn.tabs.ui.common.showPassingSnackbar
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_save_error
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FailedAnswerSnackbarEffect(
  unsaid: List<FailedAnswer>,
  snackbarHostState: SnackbarHostState,
  onAcknowledge: (List<FailedAnswer>) -> Unit,
) {
  val oldest = unsaid.firstOrNull() ?: return
  val message = stringResource(Res.string.dose_answer_save_error)
  val latestUnsaid by rememberUpdatedState(unsaid)
  InFrontEffect(oldest) { lifecycle ->
    var shown = emptyList<FailedAnswer>()
    snackbarHostState.showPassingSnackbar(message, lifecycle, onShown = { shown = latestUnsaid }) {
      onAcknowledge(shown)
    }
  }
}
