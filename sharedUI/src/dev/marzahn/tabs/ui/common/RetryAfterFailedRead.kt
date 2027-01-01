package dev.marzahn.tabs.ui.common

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retry
import kotlin.time.Duration.Companion.seconds

private val PauseAfterFailedRead = 5.seconds

internal fun <T> Flow<T>.retryAfterFailedRead(): Flow<T> = retry { failure ->
  delay(PauseAfterFailedRead)
  failure is Exception
}
