package dev.marzahn.tabs.ui.common

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

@Composable
internal fun TabsSnackbarHost(hostState: SnackbarHostState) {
  val stackButtons = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  SnackbarHost(hostState) { data -> Snackbar(data, actionOnNewLine = stackButtons) }
}
