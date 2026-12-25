package dev.marzahn.tabs.logic.lock

import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val timeAwayBeforeLocking = 1.minutes

internal class TimeAway(private val timeSource: TimeSource) {
  private var since: TimeMark? = null
  private var isBehind = false

  var isOffScreen = false
    private set
  val isRunning get() = since != null
  val isLongEnoughToLock get() = since?.let { it.elapsedNow() >= timeAwayBeforeLocking } ?: false

  fun wentOffScreen() {
    isOffScreen = true
    start()
  }

  fun wentBehind() {
    isBehind = true
    start()
  }

  fun cameOnScreen() {
    isOffScreen = false
    if (!isBehind) since = null
  }

  fun cameInFront() {
    isBehind = false
    since = null
  }

  fun startAnew() {
    since = timeSource.markNow()
  }

  private fun start() {
    if (since == null) startAnew()
  }
}
