package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun SegmentedRows(modifier: Modifier = Modifier, rows: @Composable ColumnScope.() -> Unit) =
  Column(modifier, verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.hairline), content = rows)

@Composable
internal fun SegmentGap(index: Int) {
  if (index > 0) Spacer(Modifier.height(TabsTheme.spacing.hairline))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RowGroupHeader(text: String, gapAbove: Dp = TabsTheme.spacing.extraExtraLarge) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleMediumEmphasized,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.padding(top = gapAbove, bottom = TabsTheme.spacing.small),
  )
}
