package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LowStockChangesTest {
  private val sixLeft = listOf(Low(daysLeft = 6, left("6")))

  @Test
  fun everyChangeToStockItsSettingsOrTheMedicationIsFollowed() = withLogicFixture(mondaySeven) {
    val examplin = addExamplin()
    whileObserving { observed ->
      observed.assertNext(emptyList())
      stocks.setCount(examplin.medicationId, quantity("6"))
      observed.assertNext(sixLeft)
      stocks.addRefill(examplin.medicationId, amount("1"))
      observed.assertNext(emptyList())
      takeNow(examplin, "1")
      observed.assertNext(sixLeft)
      medications.archive(examplin.medicationId)
      observed.assertNext(emptyList())
      medications.restore(examplin.medicationId)
      observed.assertNext(sixLeft)
      stocks.setLowStockSettings(examplin.medicationId, LowStockSettings(warningPeriodDays = 6))
      observed.assertNext(emptyList())
      warnUnder("10", examplin.medicationId)
      observed.assertNext(sixLeft)
      halveTheDose(examplin)
      observed.assertNext(listOf(Low(daysLeft = 12, left("6"))))
      stocks.stop(examplin.medicationId)
      observed.assertNext(emptyList())
    }
  }

  @Test
  fun aTakenDoseLeavesStockAndTheDosesToComeTogether() = withLogicFixture(mondaySeven) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("7"))
    warnUnder("10", examplin.medicationId)
    clock.current += 1.hours
    whileObserving { observed ->
      observed.assertNext(listOf(Low(daysLeft = 7, left("7"))))
      takeMondaysDose(examplin)
      observed.assertNext(listOf(Low(daysLeft = 7, left("6"))))
    }
  }

  @Test
  fun aNewDayAndAnotherTimeZoneAreFollowed() = withLogicFixture(mondaySeven) {
    val examplin = addExamplin()
    stocks.setCount(examplin.medicationId, quantity("7"))
    clock.current = Instant.parse("2026-05-04T23:59:00Z")
    takeMondaysDose(examplin)
    whileObserving { observed ->
      observed.assertNext(emptyList())
      timeZone = TimeZone.of("Europe/Berlin")
      tickMinute()
      observed.assertNext(sixLeft)
      timeZone = TimeZone.UTC
      tickMinute()
      observed.assertNext(emptyList())
      clock.current += 1.minutes
      tickMinute()
      observed.assertNext(sixLeft)
    }
  }

  private suspend fun LogicFixture.whileObserving(block: suspend (ReceiveChannel<List<Low>>) -> Unit) =
    coroutineScope {
      val observed = observeLow().produceIn(this)
      block(observed)
      observed.cancel()
    }

  private suspend fun ReceiveChannel<List<Low>>.assertNext(expected: List<Low>) =
    assertEquals(expected, withTimeout(10.seconds) { receive() })
}
