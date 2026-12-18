package dev.marzahn.tabs.ui.common

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock

private const val MILLIS_PER_MINUTE = 60_000L

internal fun minuteTickerFlow(clock: Clock): Flow<Unit> = flow {
  emit(Unit)
  while (true) {
    val nowMillis = clock.now().toEpochMilliseconds()
    val remainder = ((nowMillis % MILLIS_PER_MINUTE) + MILLIS_PER_MINUTE) % MILLIS_PER_MINUTE
    val delayMillis = MILLIS_PER_MINUTE - remainder
    delay(delayMillis)
    emit(Unit)
  }
}
