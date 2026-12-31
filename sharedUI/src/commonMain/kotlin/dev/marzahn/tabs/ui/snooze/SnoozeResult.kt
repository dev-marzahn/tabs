package dev.marzahn.tabs.ui.snooze

import kotlinx.datetime.LocalTime

sealed interface SnoozeResult {
  data class AlreadyAnswered(val doseCount: Int) : SnoozeResult

  data class Failed(val alreadyMissed: List<String>) : SnoozeResult

  data class TooLate(val stillDue: List<DoseMissedSoon>, val alreadyMissed: List<String>) : SnoozeResult

  data class Snoozed(
    val backAt: LocalTime,
    val dosesDueThen: Int,
    val missedBefore: List<DoseMissedSoon>,
    val alreadyMissed: List<String>,
  ) : SnoozeResult
}

data class DoseMissedSoon(val medication: String, val missedAt: LocalTime)
