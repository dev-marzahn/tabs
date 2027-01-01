package dev.marzahn.tabs.logic.stock

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class LowStockNotificationTest {
  @Test
  fun aLowMedicationIsNotifiedAtTenAndNotBefore() = withPhone {
    addLow()
    start()
    assertShown(null)
    assertEquals(Instant.parse("2026-05-04T10:00:00Z"), alarmAt)

    waitForTheAlarm()
    assertShown(1)
    assertEquals(Instant.parse("2026-05-05T10:00:00Z"), alarmAt)
  }

  @Test
  fun theNextCheckIsSetEvenIfTheRemindersFailBeforeIt() = withPhone {
    val failure = assertFailsWith<IllegalStateException> {
      notification.updateAlsoIfRemindersFail { error("The Reminders failed") }
    }

    assertEquals("The Reminders failed", failure.message)
    assertEquals(Instant.parse("2026-05-04T10:00:00Z"), alarmAt)
  }

  @Test
  fun aPhoneStartedAfterTenChecksOnceThatDay() = withPhone {
    addLow()
    logic.clock.current = Instant.parse("2026-05-04T15:00:00Z")
    start()
    assertShown(1)

    addLow()
    restartThePhone()
    assertShown(1)
    waitForTheAlarm()
    assertShown(2)
  }

  @Test
  fun aPhoneStartedTheNextMorningWaitsForTen() = withPhone {
    addLow()
    logic.clock.current = Instant.parse("2026-05-05T09:00:00Z")
    start()
    assertShown(null)
    assertEquals(Instant.parse("2026-05-05T10:00:00Z"), alarmAt)
  }

  @Test
  fun tenFollowsThePhonesTimeZone() = withPhone {
    start()
    logic.timeZone = TimeZone.of("Asia/Tokyo")
    addLow()
    notification.update()
    assertShown(1)
    assertEquals(Instant.parse("2026-05-05T01:00:00Z"), alarmAt)

    addLow()
    waitForTheAlarm()
    assertShown(2)
    addLow()
    logic.timeZone = TimeZone.of("America/Los_Angeles")
    notification.update()
    assertShown(2)
    assertEquals(Instant.parse("2026-05-05T17:00:00Z"), alarmAt)
    waitForTheAlarm()
    assertShown(3)
  }

  @Test
  fun aCheckOnAClockSetYearsAheadDoesNotStopTheNextOnes() = withPhone {
    logic.clock.current += 1_000.days
    start()
    waitForTheAlarm()

    logic.clock.current = mondaySeven
    addLow()
    notification.update()
    waitForTheAlarm()
    assertShown(1)
  }

  @Test
  fun theNumberDropsAndComesBackWithAWarningThatReturnsBeforeTheNextCheck() = withPhone {
    val first = addLow()
    val second = addLow()
    start()
    waitForTheAlarm()
    assertShown(2)

    refill(first)
    notification.update()
    assertShown(1)
    makeLow(first)
    notification.update()
    assertShown(2)

    refill(first)
    refill(second)
    notification.update()
    assertShown(null)
    makeLow(first)
    notification.update()
    assertShown(null)
    waitForTheAlarm()
    assertShown(null)
  }

  @Test
  fun aMedicationACheckFoundNotLowIsNotifiedTheNextTimeItGetsLow() = withPhone {
    val examplin = addLow()
    start()
    waitForTheAlarm()
    refill(examplin)
    waitForTheAlarm()
    assertShown(null)

    makeLow(examplin)
    waitForTheAlarm()
    assertShown(1)
  }

  @Test
  fun aNotificationThatWasShowingIsBackAfterARestart() = withPhone {
    addLow()
    start()
    waitForTheAlarm()

    restartThePhone()

    assertShown(1)
  }

  @Test
  fun afterARestoreOnlyTheNextCheckNotifiesAgain() = withPhone {
    addLow()
    start()
    waitForTheAlarm()

    restoreABackup()
    assertShown(null)

    waitForTheAlarm()
    assertShown(1)
  }

  @Test
  fun whileItShowsAChangeInTabsReachesItAtOnce() = withPhone {
    val examplin = addLow()
    logic.clock.current += 4.hours
    coroutineScope {
      val running = launch(start = CoroutineStart.UNDISPATCHED) { notification.keepUpToDate() }
      awaitShown(1)
      refill(examplin)
      awaitShown(null)
      running.cancel()
    }
  }
}
