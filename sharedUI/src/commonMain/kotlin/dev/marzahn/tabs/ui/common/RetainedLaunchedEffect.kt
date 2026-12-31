package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue

@Composable
internal fun RetainedLaunchedEffect(key: Any, block: suspend () -> Unit) {
  var finishedKey by retain { mutableStateOf<Any?>(null) }
  val currentBlock by rememberUpdatedState(block)
  LaunchedEffect(key) {
    if (key != finishedKey) {
      currentBlock()
      finishedKey = key
    }
  }
}
