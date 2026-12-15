package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_title
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

@Composable
fun DoseAnswerScreen(
  dueAt: LocalDateTime,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().safeDrawingPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(Res.string.dose_answer_title, dueAt.toClockTime()),
      style = MaterialTheme.typography.headlineMedium,
    )
  }
}
