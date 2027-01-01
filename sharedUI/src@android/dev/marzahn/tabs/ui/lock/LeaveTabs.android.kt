package dev.marzahn.tabs.ui.lock

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal actual fun rememberLeaveTabs(): () -> Unit {
  val activity = checkNotNull(LocalActivity.current)
  return remember(activity) { { activity.moveTaskToBack(true) } }
}
