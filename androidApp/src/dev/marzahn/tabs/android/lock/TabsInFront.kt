package dev.marzahn.tabs.android.lock

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private val timeForANewerWindowToTakeTheFocus = 500.milliseconds
private val timeForTheFocusToSettleOnTheScreen = 1.seconds

internal data class TabsWindows(val isInSplitScreen: Boolean, val isTopResumed: Boolean, val hasFocus: Boolean)

internal class TabsInFront(
  scope: CoroutineScope,
  private val isPromptOpen: StateFlow<Boolean>,
  private val timeSource: TimeSource.WithComparableMarks,
  private val readWindows: () -> TabsWindows,
) {
  private val behindFrom = MutableStateFlow<ComparableTimeMark?>(null)
  private var focusExpectedUntil: ComparableTimeMark = timeSource.markNow()

  @OptIn(ExperimentalCoroutinesApi::class)
  val isTabsBehind: Flow<Boolean> = behindFrom.transformLatest { start ->
    if (start != null) delay(start - timeSource.markNow())
    emit(start != null)
  }.distinctUntilChanged()

  init {
    scope.launch {
      isPromptOpen.drop(1).collect { isOpen ->
        if (!isOpen) expectFocusWithin(timeForTheFocusToSettleOnTheScreen)
        look()
      }
    }
  }

  fun screenCreated() = expectFocusWithin(timeForTheFocusToSettleOnTheScreen)

  fun newerWindowOpened() = expectFocusWithin(timeForANewerWindowToTakeTheFocus)

  fun look() {
    val windows = readWindows()
    behindFrom.value = when {
      windows.isInSplitScreen || isPromptOpen.value -> null
      !windows.isTopResumed -> timeSource.markNow()
      windows.hasFocus -> null
      focusExpectedUntil.hasNotPassedNow() -> focusExpectedUntil
      else -> timeSource.markNow()
    }
  }

  private fun expectFocusWithin(time: Duration) {
    focusExpectedUntil = maxOf(focusExpectedUntil, timeSource.markNow() + time)
  }
}
