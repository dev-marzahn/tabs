package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun ColumnScope.CenteredMessage(
  title: String,
  body: String,
  titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
  bodyMaxWidth: Dp? = TabsTheme.sizes.emptyBodyMaxWidth,
) {
  Text(
    text = title,
    style = titleStyle,
    color = MaterialTheme.colorScheme.onSurface,
    textAlign = TextAlign.Center,
  )
  Spacer(modifier = Modifier.height(TabsTheme.spacing.small))
  Text(
    text = body,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    modifier = if (bodyMaxWidth != null) Modifier.widthIn(max = bodyMaxWidth) else Modifier,
  )
}
