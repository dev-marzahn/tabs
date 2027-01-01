package dev.marzahn.tabs.android.lock

import android.os.SystemClock
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit

object TimeSinceBoot : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
  override fun read(): Long = SystemClock.elapsedRealtime()
}
