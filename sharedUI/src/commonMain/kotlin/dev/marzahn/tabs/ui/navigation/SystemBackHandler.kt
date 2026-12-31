package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

@Composable
internal fun SystemBackHandler(isEnabled: Boolean, onBack: () -> Unit) = NavigationBackHandler(
  state = rememberNavigationEventState(NavigationEventInfo.None),
  isBackEnabled = isEnabled,
  onBackCompleted = onBack,
)
