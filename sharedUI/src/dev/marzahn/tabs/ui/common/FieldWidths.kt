package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
@ReadOnlyComposable
internal fun fieldWidthAround(text: Dp): Dp = text + TabsTheme.spacing.large * 2

@Composable
@ReadOnlyComposable
internal fun fieldIconWidth(): Dp = TabsTheme.sizes.minTouchTarget - TabsTheme.spacing.medium
