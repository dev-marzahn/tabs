package dev.marzahn.tabs.ui.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
expect fun isSystem24HourFormat(refreshKey: Any = Unit): Boolean

@Composable
fun rememberIs24HourFormat(): Boolean {
  var resumeCount by remember { mutableIntStateOf(0) }
  LifecycleResumeEffect(Unit) {
    resumeCount++
    onPauseOrDispose { }
  }
  return isSystem24HourFormat(refreshKey = resumeCount)
}
