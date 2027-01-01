package dev.marzahn.tabs.ui.common

import kotlinx.coroutines.CancellationException

@Suppress("TooGenericExceptionCaught")
internal inline fun <T> runCatchingNonCancellation(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (error: Exception) {
    Result.failure(error)
  }
