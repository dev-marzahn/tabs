package dev.marzahn.tabs.android.lock

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.reminders.RemindersOnTestClock
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.IntakeRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@RunWith(AndroidJUnit4::class)
class RemindersWhileLockedInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val owner = FakeOwnerPrompt()
  private val reminders = RemindersOnTestClock(compose, askingThrough(owner))
  private val lock = reminders.koin.get<BiometricAppLock>()

  @Test
  fun aReminderFiresRepeatsAndTakeAllRecordsItsDoses() = withTabsLocked {
    reminders.fireNextAlarm(after = Duration.ZERO)
    reminders.fireNextAlarm(after = 10.minutes)
    reminders.awaitNextAlarm(after = 20.minutes)

    reminders.tap("Take all")

    assertTrue(awaitAnswers().all { it is Intake.Taken })
    reminders.awaitGone()
  }

  @Test
  fun snoozeBringsTheReminderBackAndSkipAllRecordsItsDoses() = withTabsLocked {
    reminders.fireNextAlarm(after = Duration.ZERO)
    reminders.tap("Snooze")
    reminders.awaitGone()
    reminders.fireNextAlarm(after = 30.minutes)

    reminders.tap("Skip all")

    assertTrue(awaitAnswers().all { it is Intake.Skipped })
    reminders.awaitGone()
  }

  private fun withTabsLocked(test: () -> Unit) {
    lock.turnOnAs(owner)
    medicationsDue.forEach { name ->
      reminders.addMedicationDue(Medication(name = name, form = MedicationForm.Tablet, unit = "tablet"), amount = "1")
    }
    lock.lock()

    test()

    assertTrue(lock.isLocked.value)
    assertEquals(listOf(Ask.Biometric), owner.asks.value)
  }

  private fun awaitAnswers(): List<Intake> {
    var intakes = emptyList<Intake>()
    compose.waitUntil("the Doses are answered", TIMEOUT_MILLIS) {
      intakes = runBlocking { reminders.koin.get<IntakeRepository>().getAll() }
      intakes.size == medicationsDue.size
    }
    return intakes
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
    val medicationsDue = listOf("Examplin", "Sampline")
  }
}
