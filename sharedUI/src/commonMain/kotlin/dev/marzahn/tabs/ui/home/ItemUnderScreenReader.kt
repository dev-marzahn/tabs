package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable

internal fun interface ItemUnderScreenReader {
  fun isStillUnderIt(): Boolean
}

@Composable
internal expect fun rememberFindItemUnderScreenReader(): () -> ItemUnderScreenReader?
