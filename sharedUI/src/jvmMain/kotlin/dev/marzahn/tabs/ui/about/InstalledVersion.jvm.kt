package dev.marzahn.tabs.ui.about

import androidx.compose.runtime.Composable

@Composable
internal actual fun installedVersionName(): String =
  throw UnsupportedOperationException("Tabs is installed only on Android")
