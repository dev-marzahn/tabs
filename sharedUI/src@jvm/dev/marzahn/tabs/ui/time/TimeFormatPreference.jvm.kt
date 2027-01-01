package dev.marzahn.tabs.ui.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

@Composable
actual fun isSystem24HourFormat(refreshKey: Any): Boolean = remember(refreshKey) {
  val shortTime = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
    null,
    FormatStyle.SHORT,
    IsoChronology.INSTANCE,
    Locale.getDefault(),
  )
  'H' in shortTime
}
