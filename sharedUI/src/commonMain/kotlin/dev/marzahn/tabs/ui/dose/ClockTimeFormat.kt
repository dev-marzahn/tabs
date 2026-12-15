package dev.marzahn.tabs.ui.dose

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.format.char

private val clockTimeFormat = LocalDateTime.Format {
  hour()
  char(':')
  minute()
}

fun LocalDateTime.toClockTime(): String = format(clockTimeFormat)
