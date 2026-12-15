package dev.marzahn.tabs.android.di

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ApplicationScope(
  dispatcher: CoroutineDispatcher = Dispatchers.IO,
  onError: (Throwable) -> Unit = { throwable ->
    Log.e(TAG, "Unhandled background error: ${throwable::class.simpleName}")
  },
) {
  private val exceptionHandler = CoroutineExceptionHandler { _, throwable -> onError(throwable) }
  private val scope = CoroutineScope(SupervisorJob() + dispatcher + exceptionHandler)

  fun launch(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)

  private companion object {
    const val TAG = "TabsApplicationScope"
  }
}
