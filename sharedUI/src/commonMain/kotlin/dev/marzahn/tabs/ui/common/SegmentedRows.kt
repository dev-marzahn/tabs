package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun SegmentedRows(modifier: Modifier = Modifier, rows: @Composable ColumnScope.() -> Unit) =
  Column(modifier, verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.hairline), content = rows)
