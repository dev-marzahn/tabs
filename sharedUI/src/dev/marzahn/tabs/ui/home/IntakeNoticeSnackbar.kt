package dev.marzahn.tabs.ui.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.intake.IntakeNotice
import dev.marzahn.tabs.ui.intake.IntakeOutcome
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_intake_expired
import dev.marzahn.tabs.ui.resources.home_intake_gone
import dev.marzahn.tabs.ui.resources.home_intake_logged
import dev.marzahn.tabs.ui.resources.home_intake_removed
import dev.marzahn.tabs.ui.resources.home_intake_saved
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun IntakeNoticeSnackbarEffect(
  notice: IntakeNotice?,
  is24Hour: Boolean,
  snackbarHostState: SnackbarHostState,
  onConsume: (Long) -> Unit,
) {
  val currentOnConsume by rememberUpdatedState(onConsume)
  val message = notice?.let { intakeNoticeMessage(it.outcome, is24Hour) }
  LaunchedEffect(notice?.id) {
    if (notice == null || message == null) return@LaunchedEffect
    snackbarHostState.showSnackbar(message)
    currentOnConsume(notice.id)
  }
}

@Composable
private fun intakeNoticeMessage(outcome: IntakeOutcome, is24Hour: Boolean): String =
  when (outcome) {
    is IntakeOutcome.Logged -> stringResource(
      Res.string.home_intake_logged,
      outcome.medicationName,
      formatClockTime(outcome.takenAt, is24Hour),
    )
    IntakeOutcome.Saved -> stringResource(Res.string.home_intake_saved)
    IntakeOutcome.Removed -> stringResource(Res.string.home_intake_removed)
    IntakeOutcome.Expired -> stringResource(Res.string.home_intake_expired)
    IntakeOutcome.Gone -> stringResource(Res.string.home_intake_gone)
  }
