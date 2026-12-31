package dev.marzahn.tabs.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import org.koin.compose.koinInject

internal enum class SaveInFront { None, Running, RunningBeforeToday }

internal fun TabsNavigator.openTodayIfHeldBack(): HeldBackToday {
  if (saveInFront != SaveInFront.RunningBeforeToday) return HeldBackToday.None
  saveInFront = SaveInFront.None
  showTopOfToday()
  return HeldBackToday.Opened
}

@Composable
internal fun HoldTodayBackWhile(isSaving: Boolean) {
  val navigator = koinInject<TabsNavigator>()
  DisposableEffect(navigator, isSaving) {
    if (isSaving) navigator.saveInFront = SaveInFront.Running
    onDispose { if (isSaving) navigator.saveInFront = SaveInFront.None }
  }
}
