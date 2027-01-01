package dev.marzahn.tabs.logic.backup

import kotlinx.coroutines.flow.StateFlow

class RestoreFailure

interface RestoreFailures {
  val unsaid: StateFlow<RestoreFailure?>

  suspend fun markAsSaid(failure: RestoreFailure)
}
