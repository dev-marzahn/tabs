package dev.marzahn.tabs.logic.backup

fun interface RestoreGate {
  suspend fun whileNoneRuns(work: suspend (lastRestoreId: Int) -> Unit)
}
