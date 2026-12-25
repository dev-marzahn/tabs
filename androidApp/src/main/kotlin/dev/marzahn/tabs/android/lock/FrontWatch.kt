package dev.marzahn.tabs.android.lock

import android.os.Build
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import dev.marzahn.tabs.android.LatestStarted
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.WeakHashMap
import kotlin.time.TimeSource

@RequiresApi(Build.VERSION_CODES.S)
class FrontWatch(lock: BiometricAppLock, prompt: SystemOwnerPrompt) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val windowsHeard = Collections.newSetFromMap(WeakHashMap<View, Boolean>())
  private val activities = LatestStarted<ComponentActivity>()
  private var isTopResumed = false
  private val inFront = TabsInFront(scope, prompt.isOpen, TimeSource.Monotonic, ::readWindows)
  private val tabsBehind = MutableStateFlow(false)
  val isTabsBehind = tabsBehind.asStateFlow()

  init {
    scope.launch {
      inFront.isTabsBehind.collect { isBehind ->
        if (isBehind) lock.wentBehind() else lock.cameInFront(isInSplitScreen())
        tabsBehind.value = isBehind
      }
    }
    scope.launch { activities.current.filterNotNull().collect { inFront.look() } }
  }

  fun bindTo(activity: ComponentActivity) {
    inFront.screenCreated()
    hearFocusOf(activity.window.decorView)
    activities.follow(activity.lifecycle, activity)
    activity.addOnMultiWindowModeChangedListener { inFront.look() }
  }

  fun topResumedChanged(isTopResumed: Boolean) {
    this.isTopResumed = isTopResumed
    inFront.look()
  }

  private fun hearFocusOf(window: View) {
    if (!windowsHeard.add(window)) return
    window.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
      if (!hasFocus && window.hasFocusableWindowOverIt()) inFront.newerWindowOpened()
      inFront.look()
    }
  }

  private fun isInSplitScreen() = activities.current.value?.isInMultiWindowMode == true

  private fun readWindows(): TabsWindows {
    val windows = WindowInspector.getGlobalWindowViews()
    windows.forEach(::hearFocusOf)
    return TabsWindows(isInSplitScreen(), isTopResumed, hasFocus = windows.any(View::hasWindowFocus))
  }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun View.hasFocusableWindowOverIt() =
  WindowInspector.getGlobalWindowViews().takeLastWhile { it !== this }.any(View::canTakeWindowFocus)

private fun View.canTakeWindowFocus(): Boolean {
  val window = layoutParams as WindowManager.LayoutParams
  return window.flags and FLAG_NOT_FOCUSABLE == 0
}
