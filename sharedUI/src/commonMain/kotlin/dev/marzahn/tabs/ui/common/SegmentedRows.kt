package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun SegmentedRows(rows: @Composable ColumnScope.() -> Unit) =
  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.hairline), content = rows)
