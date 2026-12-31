package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun CenteredMessage(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  titleModifier: Modifier = Modifier,
  titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
  bodyStyle: TextStyle = MaterialTheme.typography.bodyMedium,
  bodyMaxWidth: Dp? = TabsTheme.sizes.emptyBodyMaxWidth,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
    Text(
      text = title,
      style = titleStyle,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
      modifier = titleModifier,
    )
    Spacer(modifier = Modifier.height(TabsTheme.spacing.small))
    Text(
      text = body,
      style = bodyStyle,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = if (bodyMaxWidth != null) Modifier.widthIn(max = bodyMaxWidth) else Modifier,
    )
  }
}
