package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupNotSavedException
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.backup.BackupSink
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.backup.OpenedBackup
import dev.marzahn.tabs.logic.backup.RestoreResult
import kotlinx.coroutines.CompletableDeferred
import java.io.ByteArrayOutputStream

internal enum class FailAt { Copying, Writing }

internal class FakeBackupFiles : BackupFiles {
  val passwords = mutableListOf<String?>()
  var failAt: FailAt? = null
  var gate: CompletableDeferred<Unit>? = null

  override suspend fun create(password: String?, to: BackupSink) {
    gate?.await()
    if (failAt == FailAt.Copying) throw BackupNotSavedException()
    to.open().use { it.write(1) }
    if (failAt == FailAt.Writing) throw BackupNotSavedException()
    passwords += password
  }

  override suspend fun open(from: BackupSource, password: String?): BackupOpenResult = error("Not opened here")

  override suspend fun restore(backup: OpenedBackup): RestoreResult = error("Not restored here")
}

internal class FakeDestination(private val size: Long? = 0, private val canDelete: Boolean = true) : BackupDestination {
  var exists = true
    private set
  override var hasBegunWriting = false
    private set
  override val sink = BackupSink { ByteArrayOutputStream().also { hasBegunWriting = true } }

  override suspend fun sizeInBytes(): Long? = size

  override suspend fun delete(): Boolean {
    if (canDelete) exists = false
    return canDelete
  }
}

internal class FakeFilePicker : BackupFilePicker {
  val suggestedNames = mutableListOf<BackupFileName>()
  private var pending = CompletableDeferred<FileChoice<BackupDestination>>()

  fun answer(choice: FileChoice<BackupDestination>) {
    pending.complete(choice)
  }

  override suspend fun chooseWhereToSave(suggestedName: BackupFileName): FileChoice<BackupDestination> {
    suggestedNames += suggestedName
    pending = CompletableDeferred()
    return pending.await()
  }

  override suspend fun chooseFileToOpen(): FileChoice<BackupSource> = error("Not opened here")
}
