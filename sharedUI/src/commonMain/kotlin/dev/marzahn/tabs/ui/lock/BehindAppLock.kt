package dev.marzahn.tabs.ui.lock

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.LocalRetainedValuesStoreProvider
import androidx.compose.runtime.retain.retainManagedRetainedValuesStore
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.ui.common.HandlesStayUntilCovered
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.common.rememberScreenReader
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
internal fun BehindAppLock(backStack: List<NavKey>, content: @Composable () -> Unit) {
  val lock = koinInject<AppLock>()
  val isLocked by lock.isLocked.collectAsState()
  val whatWasOpen = retainManagedRetainedValuesStore()
  val screenReader = rememberScreenReader()
  val readerFocus = rememberReaderFocus()

  if (isLocked) {
    LockScreen(backStack, rememberFocusAfterLanding(screenReader, readerFocus))
  } else {
    LocalRetainedValuesStoreProvider(whatWasOpen) {
      UnlockedTabs(lock) { HandlesStayUntilCovered(content) }
    }
  }
  FocusAfterUnlockingEffect(lock, backStack, rememberFocusAfterLanding(screenReader, readerFocus))
}

@Composable
private fun UnlockedTabs(lock: AppLock, content: @Composable () -> Unit) {
  val isTurnedOffNoticeDue by lock.isTurnedOffNoticeDue.collectAsState()
  var areOpenDialogsShown by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val behindNotice = rememberLifecycleOwner(
    maxLifecycle = if (isTurnedOffNoticeDue) Lifecycle.State.STARTED else Lifecycle.State.RESUMED,
  )

  CompositionLocalProvider(LocalLifecycleOwner provides behindNotice) {
    Box(Modifier.onPlaced { areOpenDialogsShown = true }, propagateMinConstraints = true) { content() }
  }
  if (isTurnedOffNoticeDue && areOpenDialogsShown) {
    AppLockTurnedOffDialog(onClose = { scope.launch { lock.turnedOffNoticeSeen() } })
  }
}

@Composable
private fun FocusAfterUnlockingEffect(lock: AppLock, backStack: List<NavKey>, focusAfterLanding: FocusAfterLanding) {
  val focus = LocalFocusManager.current
  val titleFocus = koinInject<ScreenTitleFocus>()
  val window = LocalWindowInfo.current
  LaunchedEffect(lock, backStack, focusAfterLanding, focus, titleFocus, window) {
    lock.isLocked.drop(1).collectLatest { isLocked ->
      if (isLocked) return@collectLatest
      val unlockedOnto = backStack.last()
      val isInFront = { window.isWindowFocused && backStack.lastOrNull() == unlockedOnto }
      repeat(2) { withFrameNanos {} }
      focus.clearFocus()
      focusAfterLanding.moveWhile(isInFront) { titleFocus.moveToTitleOnceShown(isInFront) }
    }
  }
}
