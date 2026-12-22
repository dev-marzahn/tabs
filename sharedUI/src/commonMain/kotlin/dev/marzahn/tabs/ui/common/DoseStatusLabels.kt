package dev.marzahn.tabs.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_status_missed
import dev.marzahn.tabs.ui.resources.common_status_skipped
import dev.marzahn.tabs.ui.resources.common_status_taken
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DoseStatusLabel(
  state: DoseDisplayState,
  formatTakenAt: (LocalDateTime) -> String,
  modifier: Modifier = Modifier,
) {
  val text = when (state) {
    DoseDisplayState.Due, DoseDisplayState.Coming -> return
    is DoseDisplayState.Taken -> stringResource(Res.string.common_status_taken, formatTakenAt(state.takenAt))
    DoseDisplayState.Skipped -> stringResource(Res.string.common_status_skipped)
    DoseDisplayState.Missed -> stringResource(Res.string.common_status_missed)
  }
  AnswerLabel(text = text, isTaken = state is DoseDisplayState.Taken, modifier = modifier)
}

@Composable
internal fun AnswerLabel(text: String, isTaken: Boolean, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val style = MaterialTheme.typography.labelMedium
  Text(
    text = text,
    color = if (isTaken) colors.secondary else colors.onSurfaceVariant,
    style = if (isTaken) style.tabularFigures() else style,
    modifier = modifier,
  )
}
