package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_take_all
import dev.marzahn.tabs.ui.snooze.SnoozeButton
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SnoozeAndTakeAll(
  isSnoozeOffered: Boolean,
  onTakeAll: () -> Unit,
  onSnooze: () -> Unit,
  focus: DoseAnswerFocus,
  modifier: Modifier = Modifier,
) {
  val gap = Arrangement.spacedBy(TabsTheme.spacing.small)
  if (LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD) {
    Column(modifier = modifier, verticalArrangement = gap) {
      TakeAllButton(onTakeAll, Modifier.fillMaxWidth().then(focus.takeAllModifier))
      if (isSnoozeOffered) SnoozeButton(onSnooze, Modifier.fillMaxWidth().then(focus.snoozeModifier))
    }
  } else {
    Row(modifier = modifier, horizontalArrangement = gap) {
      if (isSnoozeOffered) SnoozeButton(onSnooze, Modifier.weight(1f).then(focus.snoozeModifier))
      TakeAllButton(onTakeAll, Modifier.weight(1f).then(focus.takeAllModifier))
    }
  }
}

@Composable
private fun TakeAllButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
  Button(onClick, modifier.heightIn(min = TabsTheme.sizes.mainButtonHeight), shape = CircleShape) {
    Text(stringResource(Res.string.dose_answer_take_all))
  }
}
