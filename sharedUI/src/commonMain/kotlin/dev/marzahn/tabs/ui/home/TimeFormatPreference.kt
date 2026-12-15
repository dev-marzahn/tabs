package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable

@Composable
expect fun isSystem24HourFormat(refreshKey: Any = Unit): Boolean
