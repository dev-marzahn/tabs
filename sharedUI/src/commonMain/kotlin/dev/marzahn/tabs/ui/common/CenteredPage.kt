package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun CenteredPage(spacing: Dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically),
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .centeredContentWidth()
      .padding(TabsTheme.spacing.screenMargin),
    content = content,
  )
}

@Composable
@ReadOnlyComposable
internal fun Modifier.centeredContentWidth(): Modifier =
  wrapContentWidth().widthIn(max = TabsTheme.sizes.maxContentWidth)
