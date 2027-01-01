package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
@ReadOnlyComposable
internal fun screenContentPadding(bottom: Dp, top: Dp = 0.dp): PaddingValues {
  val margin = TabsTheme.spacing.screenMargin
  return PaddingValues(start = margin, top = top, end = margin, bottom = bottom)
}
