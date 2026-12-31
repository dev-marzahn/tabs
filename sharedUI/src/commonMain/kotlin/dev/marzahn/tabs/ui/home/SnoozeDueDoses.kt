package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_sheet_snooze_for_all
import dev.marzahn.tabs.ui.resources.home_sheet_snooze_for_all_cd
import dev.marzahn.tabs.ui.resources.snooze_action
import dev.marzahn.tabs.ui.snooze.SnoozeOffer
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SnoozeDueDoses(
  snooze: SnoozeOffer,
  is24Hour: Boolean,
  onSnooze: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isForSeveral = snooze.dueCount > 1
  val dueTime = formatClockTime(snooze.request.dueAt.time, is24Hour)
  val label = stringResource(Res.string.snooze_action)
  val spokenForSeveral = stringResource(Res.string.home_sheet_snooze_for_all_cd, snooze.dueCount, dueTime)
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small)) {
    OutlinedButton(
      onClick = onSnooze,
      modifier = Modifier
        .heightIn(min = TabsTheme.sizes.mainButtonHeight)
        .fillMaxWidth(),
      shape = CircleShape,
    ) {
      Text(
        label,
        modifier = if (isForSeveral) {
          Modifier.clearAndSetSemantics { contentDescription = spokenForSeveral }
        } else {
          Modifier
        },
      )
    }
    if (isForSeveral) {
      Text(
        text = stringResource(Res.string.home_sheet_snooze_for_all, snooze.dueCount, dueTime),
        style = MaterialTheme.typography.bodySmall.tabularFigures(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clearAndSetSemantics {},
      )
    }
  }
}
