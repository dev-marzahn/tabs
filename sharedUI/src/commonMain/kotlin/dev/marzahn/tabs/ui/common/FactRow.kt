package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun FactRow(
  label: String,
  value: String,
  shape: Shape,
  modifier: Modifier = Modifier,
  detail: String? = null,
) {
  val typography = MaterialTheme.typography
  val secondary = MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(TabsTheme.colors.rowContainer, shape)
      .padding(TabsTheme.spacing.large)
      .semantics(mergeDescendants = true) {},
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.hairline),
  ) {
    Text(label, color = secondary, style = typography.bodyMedium)
    Text(value, style = typography.bodyLarge)
    if (detail != null) Text(detail, color = secondary, style = typography.bodyMedium)
  }
}
