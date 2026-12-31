package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun HelpText(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) = Text(
  text,
  modifier,
  MaterialTheme.colorScheme.onSurfaceVariant,
  textAlign = textAlign,
  style = MaterialTheme.typography.bodySmall,
)

@Composable
internal fun ButtonHelp(text: String) = HelpText(text, Modifier.padding(top = TabsTheme.spacing.small))
