package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun BadgedMessage(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  badge: @Composable () -> Unit,
) {
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    badge()
    Spacer(Modifier.height(TabsTheme.spacing.extraExtraLarge))
    CenteredMessage(title, body)
  }
}
