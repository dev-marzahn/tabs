package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupSink
import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_file_name_dated
import dev.marzahn.tabs.ui.resources.backup_file_name_with_password
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString

private const val BACKUP_FILE_EXTENSION = ".tabsbackup"

interface BackupFilePicker {
  suspend fun chooseWhereToSave(suggestedName: BackupFileName): FileChoice<BackupDestination>

  suspend fun chooseFileToOpen(): FileChoice<BackupSource>
}

sealed interface FileChoice<out T> {
  data class Chosen<T>(val file: T) : FileChoice<T>

  data object Closed : FileChoice<Nothing>

  data object NoPicker : FileChoice<Nothing>
}

interface BackupDestination {
  val place: String

  fun sink(onOpened: () -> Unit): BackupSink

  suspend fun keepAccess()

  suspend fun releaseAccess()

  suspend fun sizeInBytes(): Long?

  suspend fun delete(): Boolean
}

interface BackupDestinations {
  fun at(place: String): BackupDestination

  fun releaseAllAccess()
}

sealed interface BackupFileName {
  data object WithPassword : BackupFileName

  data class Dated(val savedOn: LocalDate) : BackupFileName
}

suspend fun BackupFileName.withExtension(): String {
  val name = when (this) {
    BackupFileName.WithPassword -> getString(Res.string.backup_file_name_with_password)
    is BackupFileName.Dated -> getString(Res.string.backup_file_name_dated, savedOn.toString())
  }
  return name + BACKUP_FILE_EXTENSION
}
