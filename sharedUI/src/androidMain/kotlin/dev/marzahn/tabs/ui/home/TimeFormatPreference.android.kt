package dev.marzahn.tabs.ui.home

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun isSystem24HourFormat(refreshKey: Any): Boolean {
  val context = LocalContext.current
  return remember(context, refreshKey) { DateFormat.is24HourFormat(context) }
}
