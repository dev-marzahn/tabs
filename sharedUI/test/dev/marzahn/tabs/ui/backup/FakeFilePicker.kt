package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupSource
import kotlinx.coroutines.CompletableDeferred

internal class FakeFilePicker : BackupFilePicker {
  val suggestedNames = mutableListOf<BackupFileName>()
  private var pending = CompletableDeferred<FileChoice<BackupDestination>>()

  private var pendingFile = CompletableDeferred<FileChoice<BackupSource>>()

  fun answer(choice: FileChoice<BackupDestination>) {
    pending.complete(choice)
  }

  fun answerOpening(choice: FileChoice<BackupSource>) {
    pendingFile.complete(choice)
  }

  override suspend fun chooseWhereToSave(suggestedName: BackupFileName): FileChoice<BackupDestination> {
    suggestedNames += suggestedName
    pending = CompletableDeferred()
    return pending.await()
  }

  override suspend fun chooseFileToOpen(): FileChoice<BackupSource> {
    pendingFile = CompletableDeferred()
    return pendingFile.await()
  }
}
