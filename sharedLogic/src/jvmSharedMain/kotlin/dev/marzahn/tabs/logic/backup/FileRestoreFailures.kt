package dev.marzahn.tabs.logic.backup

import dev.marzahn.tabs.logic.files.syncToDisk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private enum class RestoreState { Idle, Running, Failed }

class FileRestoreFailures internal constructor(
  private val directory: File,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RestoreFailures {
  private val changing = Mutex()
  private val _unsaid = MutableStateFlow(if (savedState() == RestoreState.Failed) RestoreFailure() else null)

  override val unsaid: StateFlow<RestoreFailure?> = _unsaid.asStateFlow()

  init {
    val saved = savedState()
    val isNewOrCutOff = saved == null || saved == RestoreState.Running
    if (isNewOrCutOff) saveByRenaming(RestoreState.Idle)
  }

  override suspend fun markAsSaid(failure: RestoreFailure) = withContext(NonCancellable + dispatcher) {
    changing.withLock {
      if (_unsaid.value == failure) changeTo(RestoreState.Idle)
    }
  }

  internal suspend fun keepFailureOf(restore: suspend () -> RestoreResult): RestoreResult {
    val hasBegun = changing.withLock { changeTo(RestoreState.Running) }
    val result = if (hasBegun) restore() else RestoreResult.NothingRestored
    val end = if (result == RestoreResult.NothingRestored) RestoreState.Failed else RestoreState.Idle
    changing.withLock { changeTo(end) }
    return result
  }

  private fun changeTo(state: RestoreState): Boolean {
    val isSaved = saveByRenaming(state)
    _unsaid.value = if (state == RestoreState.Failed) RestoreFailure() else null
    return isSaved
  }

  private fun saveByRenaming(state: RestoreState): Boolean = try {
    val saved = savedState()
    if (saved == null) fileOf(state).createNewFile() else fileOf(saved).renameTo(fileOf(state))
    directory.syncToDisk()
    savedState() == state
  } catch (_: IOException) {
    false
  }

  private fun savedState(): RestoreState? = RestoreState.entries.firstOrNull { fileOf(it).exists() }

  private fun fileOf(state: RestoreState) = File(directory, "restore-${state.name.lowercase()}")
}
