package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.backup.DataInTabs
import dev.marzahn.tabs.logic.backup.RemindersAfterRestore
import dev.marzahn.tabs.logic.backup.RestoreFailure
import dev.marzahn.tabs.logic.backup.RestoreFailures
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import dev.marzahn.tabs.ui.backup.RestoredBackupNotices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retry
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

private val PauseAfterFailedRead = 5.seconds

sealed interface RestoredRemindersNotice {
  data class NotSet(val data: DataInTabs, val onceSet: BackupRestored? = null) : RestoredRemindersNotice
  data object SetByRetry : RestoredRemindersNotice
  data class BackupRestored(val medicationCount: Int) : RestoredRemindersNotice
  data class NothingRestored(val failure: RestoreFailure) : RestoredRemindersNotice
}

class RestoredReminders(
  afterRestore: RemindersAfterRestore,
  private val scheduler: ReminderScheduler,
  private val failures: RestoreFailures,
) : RestoredBackupNotices {
  private val scopeOutlivingToday = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val _notice = MutableStateFlow<RestoredRemindersNotice?>(null)
  val notice: StateFlow<RestoredRemindersNotice?> = combine(_notice, failures.unsaid) { notice, failure ->
    failure?.let(RestoredRemindersNotice::NothingRestored) ?: notice
  }.stateIn(scopeOutlivingToday, SharingStarted.Eagerly, null)

  init {
    afterRestore.notSetFor
      .retry { failure ->
        delay(PauseAfterFailedRead)
        failure is Exception
      }
      .onEach { data ->
        _notice.update { if (data == null) it.onceRemindersAreSet() else it.whileNotSetFor(data) }
      }
      .launchIn(scopeOutlivingToday)
  }

  override fun post(medicationCount: Int, remindersAreSet: Boolean) {
    val restored = RestoredRemindersNotice.BackupRestored(medicationCount)
    _notice.value =
      if (remindersAreSet) restored else RestoredRemindersNotice.NotSet(DataInTabs.Restored, onceSet = restored)
  }

  suspend fun tryAgain(): Boolean = scopeOutlivingToday.async {
    scheduler.tryReschedule().also { areSet ->
      if (areSet) _notice.update { it.onceRemindersAreSet() ?: RestoredRemindersNotice.SetByRetry }
    }
  }.await()

  override fun failureWasSaid() {
    failures.unsaid.value?.let { dismiss(RestoredRemindersNotice.NothingRestored(it)) }
  }

  fun dismiss(answered: RestoredRemindersNotice) {
    if (answered is RestoredRemindersNotice.NothingRestored) {
      scopeOutlivingToday.launch { failures.markAsSaid(answered.failure) }
    }
    _notice.compareAndSet(answered, null)
  }
}

private fun RestoredRemindersNotice?.onceRemindersAreSet(): RestoredRemindersNotice? =
  if (this is RestoredRemindersNotice.NotSet) onceSet else this

private fun RestoredRemindersNotice?.whileNotSetFor(data: DataInTabs): RestoredRemindersNotice.NotSet =
  if (this is RestoredRemindersNotice.NotSet && this.data == data) this else RestoredRemindersNotice.NotSet(data)
