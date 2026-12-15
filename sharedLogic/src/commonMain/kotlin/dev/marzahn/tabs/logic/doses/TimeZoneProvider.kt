package dev.marzahn.tabs.logic.doses

import kotlinx.datetime.TimeZone

fun interface TimeZoneProvider {
  fun current(): TimeZone
}
