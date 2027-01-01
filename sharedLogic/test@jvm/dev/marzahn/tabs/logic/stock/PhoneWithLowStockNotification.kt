package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal fun withPhone(block: suspend PhoneWithLowStockNotification.() -> Unit) =
  withLogicFixture(mondaySeven) { PhoneWithLowStockNotification(this).block() }

internal class PhoneWithLowStockNotification(val logic: LogicFixture) {
  private val shown = MutableStateFlow<ShownLowStock?>(null)
  var alarmAt: Instant? = null
    private set
  private var lastRestoreId = 0
  private var stored = LowStockNotice()
  private val store = object : LowStockNoticeStore {
    override suspend fun read() = stored

    override suspend fun write(notice: LowStockNotice) {
      stored = notice
    }
  }
  var notification = createNotification()
    private set

  private fun createNotification() = LowStockNotification(
    clock = logic.clock,
    timeZoneProvider = { logic.timeZone },
    lowStocks = logic.lowStocks,
    notices = LowStockNotices(store, restores = { work -> work(lastRestoreId) }),
    notifier = object : LowStockNotifier {
      override fun show(lowStock: ShownLowStock) {
        shown.value = lowStock
      }

      override fun correctIfInShade(lowStock: ShownLowStock) {
        if (shown.value != null) show(lowStock)
      }

      override fun cancel() {
        shown.value = null
      }
    },
    alarm = { alarmAt = it },
  )

  suspend fun start() {
    notification = createNotification()
    notification.update()
  }

  suspend fun restartThePhone() {
    shown.value = null
    alarmAt = null
    logic.clock.current += 1.minutes
    start()
    notification.updateAndShowIfMissing()
  }

  suspend fun restoreABackup() {
    lastRestoreId++
    shown.value = null
    notification.update()
  }

  fun swipe(): Instant {
    val swiped = checkNotNull(shown.value)
    shown.value = null
    return swiped.notifiedAt
  }

  suspend fun waitForTheAlarm() {
    logic.clock.current = checkNotNull(alarmAt)
    notification.update()
  }

  suspend fun addLow(): Long = logic.addExamplin().medicationId.also { makeLow(it) }

  suspend fun makeLow(medicationId: Long) = logic.stocks.setCount(medicationId, StockQuantity.ZERO)

  suspend fun refill(medicationId: Long) = logic.stocks.addRefill(medicationId, amount("100"))

  fun assertShown(expected: Int?) = assertEquals(expected, shown.value?.medicationCount)

  suspend fun awaitShown(expected: Int?) =
    withTimeout(10.seconds) { shown.first { it?.medicationCount == expected } }
}
