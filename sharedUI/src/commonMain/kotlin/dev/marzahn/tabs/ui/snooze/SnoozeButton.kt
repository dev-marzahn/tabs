package dev.marzahn.tabs.ui.snooze

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.snooze_action
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SnoozeButton(onClick: () -> Unit, modifier: Modifier = Modifier, labelModifier: Modifier = Modifier) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = TabsTheme.sizes.mainButtonHeight),
    shape = CircleShape,
  ) {
    Text(
      text = stringResource(Res.string.snooze_action),
      modifier = labelModifier,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
