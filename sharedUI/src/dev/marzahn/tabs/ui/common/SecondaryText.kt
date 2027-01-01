package dev.marzahn.tabs.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle

@Composable
internal fun SecondaryText(text: String, style: TextStyle = MaterialTheme.typography.bodyLarge) =
  Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = style)
