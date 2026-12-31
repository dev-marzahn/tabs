package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun ButtonHelp(text: String) = Text(
  text,
  Modifier.padding(top = TabsTheme.spacing.small),
  MaterialTheme.colorScheme.onSurfaceVariant,
  style = MaterialTheme.typography.bodySmall,
)
