package dev.marzahn.tabs.android.lowstock

import dev.marzahn.tabs.logic.stock.LowStockNotice
import dev.marzahn.tabs.logic.stock.ShownLowStock
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class FileLowStockNoticeStoreTest {
  private val directory = Files.createTempDirectory("low-stock").toFile()
  private var timesUnreadable = 0

  @AfterTest
  fun tearDown() {
    directory.deleteRecursively()
  }

  @Test
  fun whatWasNotifiedIsReadAfterARestart() = runBlocking {
    val notice = LowStockNotice(
      restoreId = 7,
      lastCheckAt = Instant.parse("2026-12-15T10:00:00Z"),
      notifiedMedicationIds = setOf(1, 3),
      shown = ShownLowStock(medicationCount = 2, notifiedAt = Instant.parse("2026-12-14T10:00:00.123456789Z")),
    )

    assertEquals(LowStockNotice(), store().read())
    store().write(notice)

    assertEquals(notice, store().read())
    assertEquals(0, timesUnreadable)
  }

  @Test
  fun aFileThatCannotBeReadIsReportedAndCountsAsNothingNotified() = runBlocking {
    directory.resolve("low-stock-notification.json").writeText("{")

    assertEquals(LowStockNotice(), store().read())
    assertEquals(1, timesUnreadable)
  }

  private fun store() = FileLowStockNoticeStore(directory, onUnreadable = { timesUnreadable++ })
}
