package dev.marzahn.tabs.ui.common

import kotlinx.datetime.LocalDateTime

sealed interface DoseDisplayState {
  data object Coming : DoseDisplayState
  data object Due : DoseDisplayState
  data object Missed : DoseDisplayState
  data object Skipped : DoseDisplayState
  data class Taken(
    val takenAt: LocalDateTime,
    val recordedAfterMissed: Boolean = false,
  ) : DoseDisplayState
}

internal val DoseDisplayState.mark: DoseMark
  get() = when (this) {
    DoseDisplayState.Coming -> DoseMark.Coming
    DoseDisplayState.Due -> DoseMark.Due
    DoseDisplayState.Missed -> DoseMark.Missed
    DoseDisplayState.Skipped -> DoseMark.Skipped
    is DoseDisplayState.Taken -> DoseMark.Taken
  }
