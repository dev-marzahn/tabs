package dev.marzahn.tabs.ui.backup

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface BackupSave {
  val isBusy: Boolean
    get() = this is InProgress || this is CleaningUpAfterStop

  sealed interface SinceStart : BackupSave

  data object None : SinceStart

  data class InProgress(val form: SaveBackupForm) : SinceStart

  data object CleaningUpAfterStop : SinceStart

  data class FromBeforeStop(val result: Result) : BackupSave

  @Serializable
  sealed interface Result : BackupSaveRecord

  @Serializable
  sealed interface Ended : SinceStart, Result

  @Serializable
  @SerialName("saved")
  data class Saved(val hasPassword: Boolean) : Ended

  @Serializable
  @SerialName("notSaved")
  data class NotSaved(val remains: SaveRemains) : Ended

  @Serializable
  @SerialName("cutOff")
  data class CutOff(val remains: SaveRemains) : Result
}

@Serializable
data class SaveRemains(val replacedFileIsGone: Boolean = false, val fileLeft: FileLeft? = null)

@Serializable
enum class FileLeft { Incomplete, MaybeOlder }

@Serializable
sealed interface BackupSaveRecord

@Serializable
@SerialName("unfinished")
data class UnfinishedSave(
  val place: String,
  val sizeBefore: Long? = null,
  val hasBegunWriting: Boolean = false,
) : BackupSaveRecord

interface BackupSaveRecords {
  fun read(): BackupSaveRecord?

  fun write(record: BackupSaveRecord): Boolean

  fun clear()
}
