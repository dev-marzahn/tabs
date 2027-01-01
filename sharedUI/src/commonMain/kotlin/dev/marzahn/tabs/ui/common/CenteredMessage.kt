package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CenteredMessage(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  titleModifier: Modifier = Modifier,
  titleStyle: TextStyle = MaterialTheme.typography.titleLargeEmphasized,
  bodyStyle: TextStyle = MaterialTheme.typography.bodyMedium,
  bodyMaxWidth: Dp? = TabsTheme.sizes.emptyBodyMaxWidth,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
    CenteredText(title, titleStyle, MaterialTheme.colorScheme.onSurface, titleModifier)
    Spacer(modifier = Modifier.height(TabsTheme.spacing.small))
    CenteredText(
      text = body,
      style = bodyStyle,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = if (bodyMaxWidth != null) Modifier.widthIn(max = bodyMaxWidth) else Modifier,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ResultMessage(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  titleModifier: Modifier = Modifier,
) = CenteredMessage(
  title = title,
  body = body,
  modifier = modifier,
  titleModifier = titleModifier,
  titleStyle = MaterialTheme.typography.headlineSmallEmphasized,
  bodyStyle = MaterialTheme.typography.bodyLarge,
  bodyMaxWidth = null,
)

@Composable
private fun CenteredText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
  Text(text, modifier, color, textAlign = TextAlign.Center, style = style)
}
