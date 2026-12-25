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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.WeakHashMap
import kotlin.time.Duration.Companion.milliseconds

private val timeForTabsToTakeTheFocus = 500.milliseconds

internal enum class InFront { Tabs, TabsAnyMoment, SomethingElse }

@RequiresApi(Build.VERSION_CODES.S)
class FrontWatch(lock: BiometricAppLock, private val prompt: SystemOwnerPrompt) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val inFront = MutableStateFlow(InFront.Tabs)
  private val windowsHeard = Collections.newSetFromMap(WeakHashMap<View, Boolean>())
  private val activities = LatestStarted<ComponentActivity>()
  private var isTopResumed = false
  private var isFocusOnItsWay = true
  private val tabsBehind = MutableStateFlow(false)
  val isTabsBehind = tabsBehind.asStateFlow()

  init {
    scope.launch {
      inFront.isTabsBehind().collect { isBehind ->
        if (isBehind) lock.wentBehind() else lock.cameInFront()
        tabsBehind.value = isBehind
      }
    }
    scope.launch {
      prompt.isOpen.drop(1).collect { isOpen ->
        if (!isOpen) isFocusOnItsWay = true
        look()
      }
    }
    scope.launch { activities.current.filterNotNull().collect { look() } }
  }

  fun bindTo(activity: ComponentActivity) {
    isFocusOnItsWay = true
    hearFocusOf(activity.window.decorView)
    activities.follow(activity.lifecycle, activity)
    activity.addOnMultiWindowModeChangedListener { look() }
  }

  fun topResumedChanged(isTopResumed: Boolean) {
    this.isTopResumed = isTopResumed
    look()
  }

  private fun hearFocusOf(window: View) {
    if (!windowsHeard.add(window)) return
    window.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
      if (!hasFocus) isFocusOnItsWay = window.hasFocusableWindowOverIt()
      look()
    }
  }

  private fun look() {
    val windows = WindowInspector.getGlobalWindowViews()
    windows.forEach(::hearFocusOf)
    val isInSplitScreen = activities.current.value?.isInMultiWindowMode == true
    inFront.value = when {
      isInSplitScreen || prompt.isOpen.value -> InFront.Tabs
      !isTopResumed -> InFront.SomethingElse
      windows.any(View::hasWindowFocus) -> InFront.Tabs
      isFocusOnItsWay -> InFront.TabsAnyMoment
      else -> InFront.SomethingElse
    }
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<InFront>.isTabsBehind(): Flow<Boolean> = transformLatest { inFront ->
  if (inFront == InFront.TabsAnyMoment) delay(timeForTabsToTakeTheFocus)
  emit(inFront != InFront.Tabs)
}.distinctUntilChanged()

@RequiresApi(Build.VERSION_CODES.S)
private fun View.hasFocusableWindowOverIt() =
  WindowInspector.getGlobalWindowViews().takeLastWhile { it !== this }.any(View::canTakeWindowFocus)

private fun View.canTakeWindowFocus(): Boolean {
  val window = layoutParams as WindowManager.LayoutParams
  return window.flags and FLAG_NOT_FOCUSABLE == 0
}
