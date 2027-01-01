package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Instant

interface LowStockNotifier {
  fun show(lowStock: ShownLowStock)
  fun correctIfInShade(lowStock: ShownLowStock)
  fun cancel()
}

fun interface LowStockAlarm {
  fun set(at: Instant)
}

class LowStockNotification(
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
  private val lowStocks: LowStocks,
  private val notices: LowStockNotices,
  private val notifier: LowStockNotifier,
  private val alarm: LowStockAlarm,
) {
  suspend fun keepUpToDate() {
    update()
    notices.isShown.collectLatest { isShown ->
      if (isShown) lowStocks.observe().collect { update() }
    }
  }

  suspend fun update() = update(showEarlier = notifier::correctIfInShade)

  suspend fun updateAlsoIfRemindersFail(remindersWork: suspend () -> Unit) {
    try {
      remindersWork()
    } finally {
      update()
    }
  }

  suspend fun updateAndShowIfMissing() = update(showEarlier = notifier::show)

  suspend fun onSwipedAway(notifiedAt: Instant) = notices.change(
    change = { it.afterSwipeOf(notifiedAt) },
    onceStored = { _, after -> if (after.shown == null) notifier.cancel() },
  )

  private suspend fun update(showEarlier: (ShownLowStock) -> Unit) = notices.change(
    change = ::checkedOrCorrected,
    onceStored = { before, after ->
      val shown = after.shown
      when {
        shown == null -> notifier.cancel()
        shown.notifiedAt == before.shown?.notifiedAt -> showEarlier(shown)
        else -> notifier.show(shown)
      }
    },
  )

  private suspend fun checkedOrCorrected(notice: LowStockNotice): LowStockNotice {
    val now = clock.now()
    val zone = timeZoneProvider.current()
    alarm.set(nextLowStockCheckAfter(now, zone))
    return when {
      notice.isCheckDue(now, zone) -> notice.afterCheck(lowMedicationIds(), now)
      notice.shown != null -> notice.afterChange(lowMedicationIds())
      else -> notice
    }
  }

  private suspend fun lowMedicationIds(): Set<Long> =
    lowStocks.observe().first().mapTo(mutableSetOf()) { it.medication.id }
}
