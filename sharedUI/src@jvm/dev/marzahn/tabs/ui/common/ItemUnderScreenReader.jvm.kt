package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberFindItemUnderScreenReader(): () -> ItemUnderScreenReader? = { null }
