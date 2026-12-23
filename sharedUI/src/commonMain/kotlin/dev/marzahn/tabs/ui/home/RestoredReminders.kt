package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.backup.DataInTabs
import dev.marzahn.tabs.logic.backup.RemindersAfterRestore
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.tryReschedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retry
import kotlin.time.Duration.Companion.seconds

private val PauseAfterFailedRead = 5.seconds

enum class RestoredRemindersNotice { NotSet, SetByRetry }

class RestoredReminders(
  afterRestore: RemindersAfterRestore,
  private val scheduler: ReminderScheduler,
) {
  private val scopeOutlivingToday = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val _notice = MutableStateFlow<RestoredRemindersNotice?>(null)
  val notice: StateFlow<RestoredRemindersNotice?> = _notice.asStateFlow()

  init {
    afterRestore.notSetFor
      .retry { failure ->
        delay(PauseAfterFailedRead)
        failure is Exception
      }
      .onEach { data ->
        if (data == DataInTabs.Restored) {
          _notice.value = RestoredRemindersNotice.NotSet
        } else {
          dismiss(RestoredRemindersNotice.NotSet)
        }
      }
      .launchIn(scopeOutlivingToday)
  }

  suspend fun tryAgain(): Boolean = scopeOutlivingToday.async {
    scheduler.tryReschedule().also { areSet ->
      if (areSet) _notice.value = RestoredRemindersNotice.SetByRetry
    }
  }.await()

  fun dismiss(answered: RestoredRemindersNotice) {
    _notice.compareAndSet(answered, null)
  }
}
