package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.logic.backup.BackupSource
import dev.marzahn.tabs.logic.backup.OpenedBackup
import kotlinx.datetime.LocalDateTime

sealed interface RestoreStep {
  val interceptsSystemBack: Boolean
    get() = false

  data object Opening : RestoreStep

  data class EnteringPassword(
    val file: BackupSource,
    val password: String = "",
    val error: RestorePasswordError? = null,
    val refusals: Int = 0,
    val isChecking: Boolean = false,
  ) : RestoreStep {
    fun refused(error: RestorePasswordError) = copy(error = error, refusals = refusals + 1, isChecking = false)

    override fun toString(): String = "EnteringPassword(error=$error)"
  }

  data class FileRefused(val file: BackupSource, val problem: FileProblem) : RestoreStep

  data object MedicationsUnreadable : RestoreStep

  sealed interface HoldingBackup : RestoreStep {
    val backup: OpenedBackup
  }

  data class Confirming(
    override val backup: OpenedBackup,
    val savedAt: LocalDateTime,
    val medicationsInTabs: Int,
  ) : HoldingBackup

  data object Restoring : RestoreStep {
    override val interceptsSystemBack = true
  }

  data class NothingRestored(override val backup: OpenedBackup) : HoldingBackup {
    override val interceptsSystemBack = true
  }
}

sealed interface RestoreProgress {
  val step: RestoreStep?

  data class Underway(override val step: RestoreStep) : RestoreProgress

  data class Ended(override val step: RestoreStep?, val exit: RestoreExit) : RestoreProgress
}

enum class RestoreExit { Back, Today }

enum class RestorePasswordError { Missing, Wrong }
