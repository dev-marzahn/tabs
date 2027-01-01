package dev.marzahn.tabs.android.lock

import android.graphics.Paint
import android.os.Build
import android.view.View
import android.view.View.LAYER_TYPE_HARDWARE
import android.view.View.LAYER_TYPE_NONE
import android.view.Window
import android.view.WindowInsets
import android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE
import android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
import android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.marzahn.tabs.logic.lock.AppLock
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val FRAMES_UNTIL_THE_LOCK_SCREEN_REPLACED_THE_CONTENTS = 3
private val invisible = Paint().apply { alpha = 0 }

@RequiresApi(Build.VERSION_CODES.S)
internal fun ComponentActivity.coverContentsWhile(isTabsBehind: StateFlow<Boolean>, lock: AppLock) {
  val isCovered = combine(isTabsBehind, lock.isOn, lock.isLocked) { isBehind, isLockOn, isLocked ->
    isBehind && isLockOn && !isLocked
  }.distinctUntilChanged()
  lifecycleScope.launch { lock.isOn.collect(window::keepKeyboardClosedOnReturnWhile) }
  lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
      isCovered.collectLatest { mustCover ->
        if (mustCover) {
          closeKeyboard()
          withPlainWindowInFront { coverEachWindowAsItOpens() }
        } else {
          if (lock.isLocked.value) repeat(FRAMES_UNTIL_THE_LOCK_SCREEN_REPLACED_THE_CONTENTS) { awaitFrame() }
          uncoverWindows()
        }
      }
    }
  }
}

private fun Window.keepKeyboardClosedOnReturnWhile(isLockOn: Boolean) {
  val keyboardOnReturn = if (isLockOn) SOFT_INPUT_STATE_HIDDEN else SOFT_INPUT_STATE_UNSPECIFIED
  setSoftInputMode(attributes.softInputMode and SOFT_INPUT_MASK_STATE.inv() or keyboardOnReturn)
}

@RequiresApi(Build.VERSION_CODES.S)
private suspend fun coverEachWindowAsItOpens() {
  while (true) {
    contentsOfWindows().filter { it.layerType == LAYER_TYPE_NONE }
      .forEach { it.setLayerType(LAYER_TYPE_HARDWARE, invisible) }
    awaitFrame()
  }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun uncoverWindows() = contentsOfWindows().forEach { it.setLayerType(LAYER_TYPE_NONE, null) }

@RequiresApi(Build.VERSION_CODES.S)
private fun closeKeyboard() = WindowInspector.getGlobalWindowViews().forEach {
  it.windowInsetsController?.hide(WindowInsets.Type.ime())
}

@RequiresApi(Build.VERSION_CODES.S)
private fun contentsOfWindows() = WindowInspector.getGlobalWindowViews().filter { it !is PlainWindow }.map { window ->
  window.findViewById<View>(android.R.id.content) ?: window
}
