package dev.marzahn.tabs.android.di

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class ApplicationScopeTest {
  @Test
  fun catchesUnhandledErrorsWithoutCancellingSiblingJobs() = runBlocking {
    val errors = AtomicInteger(0)
    val completed = AtomicInteger(0)
    val scope = ApplicationScope(
      dispatcher = Dispatchers.Unconfined,
      onError = { errors.incrementAndGet() },
    )

    scope.launch { throw IllegalStateException("boom") }.join()
    scope.launch { completed.incrementAndGet() }.join()

    assertEquals(1, errors.get())
    assertEquals(1, completed.get())
  }
}
