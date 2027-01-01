package dev.marzahn.tabs.logic.database

import kotlinx.coroutines.CancellationException
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

class ReplacedDataException : CancellationException("The data this was based on has been replaced")

class BasedOnRestore(private val restoreId: Int) : AbstractCoroutineContextElement(BasedOnRestore) {
  fun ensureIsLast(lastRestoreId: Int) {
    if (restoreId != lastRestoreId) throw ReplacedDataException()
  }

  companion object Key : CoroutineContext.Key<BasedOnRestore>
}
