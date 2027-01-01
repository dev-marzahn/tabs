package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupNotSavedException
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.backup.BackupSink
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.backup.OpenedBackup
import dev.marzahn.tabs.logic.backup.RestoreResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import java.io.ByteArrayOutputStream

internal enum class SaveStep { Copying, Writing }

internal class FakeBackupFiles(var failAt: SaveStep? = null, private val hangAt: SaveStep? = null) : BackupFiles {
  val passwords = mutableListOf<String?>()
  var gate: CompletableDeferred<Unit>? = null

  override suspend fun create(password: String?, to: BackupSink) {
    gate?.await()
    reach(SaveStep.Copying)
    to.open().use { it.write(1) }
    reach(SaveStep.Writing)
    passwords += password
  }

  override suspend fun open(from: BackupSource, password: String?): BackupOpenResult = error("Not opened here")

  override suspend fun restore(backup: OpenedBackup): RestoreResult = error("Not restored here")

  private suspend fun reach(step: SaveStep) {
    if (hangAt == step) awaitCancellation()
    if (failAt == step) throw BackupNotSavedException()
  }
}

internal class FakeDestination(
  var size: Long? = 0,
  private val canDelete: Boolean = true,
  override val place: String = "place",
) : BackupDestination {
  var exists = true
    private set
  var isAccessKept = false
    private set

  override fun sink(onOpened: () -> Unit) = BackupSink { ByteArrayOutputStream().also { onOpened() } }

  override suspend fun keepAccess() {
    isAccessKept = true
  }

  override suspend fun releaseAccess() = loseAccess()

  fun loseAccess() {
    isAccessKept = false
  }

  override suspend fun sizeInBytes(): Long? = size

  override suspend fun delete(): Boolean {
    if (canDelete) exists = false
    return canDelete
  }
}

internal class FakeDestinations(private val destination: FakeDestination) : BackupDestinations {
  override fun at(place: String) = destination

  override fun releaseAllAccess() = destination.loseAccess()
}

internal class FakeRecords : BackupSaveRecords {
  var record: BackupSaveRecord? = null
  var canWrite: (BackupSaveRecord) -> Boolean = { true }

  override fun read(): BackupSaveRecord? = record

  override fun write(record: BackupSaveRecord): Boolean = canWrite(record).also { if (it) this.record = record }

  override fun clear() {
    record = null
  }
}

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
