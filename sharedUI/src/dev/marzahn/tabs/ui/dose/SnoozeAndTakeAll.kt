package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import dev.marzahn.tabs.ui.common.PairedButton
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.StackedTabsButtons
import dev.marzahn.tabs.ui.common.TabsButtonPair
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_take_all
import dev.marzahn.tabs.ui.resources.snooze_action
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SnoozeAndTakeAll(
  isSnoozeOffered: Boolean,
  onTakeAll: () -> Unit,
  onSnooze: () -> Unit,
  focus: DoseAnswerFocus,
) {
  val takeAll = PairedButton(
    label = stringResource(Res.string.dose_answer_take_all),
    style = TabsButtonStyle.Filled,
    onClick = onTakeAll,
    modifier = focus.takeAllModifier,
  )
  val snooze = PairedButton(
    label = stringResource(Res.string.snooze_action),
    style = TabsButtonStyle.Outlined,
    onClick = onSnooze,
    modifier = focus.snoozeModifier,
  )
  val isStacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  if (isSnoozeOffered && !isStacked) {
    TabsButtonPair(first = snooze, last = takeAll)
  } else {
    StackedTabsButtons(listOfNotNull(takeAll, snooze.takeIf { isSnoozeOffered }), gap = TabsTheme.spacing.small)
  }
}
