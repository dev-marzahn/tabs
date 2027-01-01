package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import dev.marzahn.tabs.ui.theme.TabsTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CenteredMessage(title: String, body: String) = MessageColumn {
  CenteredText(title, MaterialTheme.typography.titleLargeEmphasized)
  val narrow = Modifier.widthIn(max = TabsTheme.sizes.emptyBodyMaxWidth)
  CenteredText(body, MaterialTheme.typography.bodyMedium, narrow, MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ResultMessage(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  titleModifier: Modifier = Modifier,
) = MessageColumn(modifier) {
  CenteredText(title, MaterialTheme.typography.headlineSmallEmphasized, titleModifier)
  CenteredText(body, MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MessageColumn(modifier: Modifier = Modifier, texts: @Composable ColumnScope.() -> Unit) =
  Column(modifier, Arrangement.spacedBy(TabsTheme.spacing.small), Alignment.CenterHorizontally, texts)

@Composable
internal fun CenteredText(
  text: String,
  style: TextStyle,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.onSurface,
) = Text(text, modifier, color, textAlign = TextAlign.Center, style = style)
