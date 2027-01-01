package dev.marzahn.tabs.ui.common

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

@Composable
internal fun SaveErrorSnackbarEffect(
  errorId: Int?,
  message: String,
  snackbarHostState: SnackbarHostState,
  onDismiss: (Int) -> Unit,
) {
  val currentOnDismiss by rememberUpdatedState(onDismiss)
  LaunchedEffect(errorId) {
    if (errorId != null) {
      snackbarHostState.showSnackbar(message)
      currentOnDismiss(errorId)
    }
  }
}
