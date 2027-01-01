package dev.marzahn.tabs.ui.time

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

fun readSystem24HourFormat(context: Context): Boolean = DateFormat.is24HourFormat(context)

@Composable
actual fun isSystem24HourFormat(refreshKey: Any): Boolean {
  val context = LocalContext.current
  return remember(context, refreshKey) { readSystem24HourFormat(context) }
}
