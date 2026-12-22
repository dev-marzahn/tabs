package dev.marzahn.tabs.ui.backup

import androidx.compose.runtime.Composable

@Composable
internal expect fun rememberScreenReaderAnnouncer(): (String) -> Unit
