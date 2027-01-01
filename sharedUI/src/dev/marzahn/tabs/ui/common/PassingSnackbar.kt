package dev.marzahn.tabs.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

private val TimeToBeSeen = 500.milliseconds

@Composable
internal fun PassingSnackbarEffect(message: String, snackbarHostState: SnackbarHostState, onAcknowledge: () -> Unit) {
  InFrontEffect(message) { lifecycle ->
    snackbarHostState.showPassingSnackbar(message, lifecycle, onAcknowledge = onAcknowledge)
  }
}

@Composable
internal fun InFrontEffect(key: Any, show: suspend (Lifecycle) -> Unit) {
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val currentShow by rememberUpdatedState(show)
  LaunchedEffect(lifecycle, key) {
    lifecycle.withResumed {}
    currentShow(lifecycle)
  }
}

internal suspend fun SnackbarHostState.showUntilClosed(message: String) =
  showSnackbar(message, withDismissAction = true, duration = SnackbarDuration.Indefinite)

internal suspend fun SnackbarHostState.showPassingSnackbar(
  message: String,
  lifecycle: Lifecycle,
  onShown: () -> Unit = {},
  onAcknowledge: () -> Unit,
) {
  var wasSeen = false
  try {
    while (!wasSeen) {
      lifecycle.withResumed {}
      showOnce(PassingSnackbarVisuals(message), lifecycle, onShown, onSeen = { wasSeen = true })
    }
  } finally {
    if (wasSeen) onAcknowledge()
  }
}

private suspend fun SnackbarHostState.showOnce(
  visuals: PassingSnackbarVisuals,
  lifecycle: Lifecycle,
  onShown: () -> Unit,
  onSeen: () -> Unit,
) = coroutineScope {
  val watchingForItsTurn = launch {
    snapshotFlow { currentSnackbarData?.visuals }.first { it === visuals }
    onShown()
    delay(TimeToBeSeen)
    lifecycle.withResumed(onSeen)
  }
  showSnackbar(visuals)
  watchingForItsTurn.cancel()
}

private class PassingSnackbarVisuals(override val message: String) : SnackbarVisuals {
  override val actionLabel: String? = null
  override val withDismissAction = false
  override val duration = SnackbarDuration.Short
}
