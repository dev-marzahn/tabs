package dev.marzahn.tabs.android.lock

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.di.ApplicationScope
import dev.marzahn.tabs.android.di.androidAppModule
import dev.marzahn.tabs.android.grantExactAlarms
import dev.marzahn.tabs.android.grantNotifications
import dev.marzahn.tabs.android.reminders.ReminderIntents
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.Koin
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class RemindersWhileLockedInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val notificationManager = context.getSystemService(NotificationManager::class.java)
  private val alarmManager = context.getSystemService(AlarmManager::class.java)
  private val owner = FakeOwnerPrompt()
  private val dueAt = Clock.System.todayIn(TimeZone.UTC).plus(1, DateTimeUnit.DAY).atTime(LocalTime(8, 0))
  private val dueInstant = dueAt.toInstant(TimeZone.UTC)
  private val clock = object : Clock {
    @Volatile
    var current = dueInstant - 1.minutes

    override fun now(): Instant = current
  }
  private val koin = GlobalContext.get().apply {
    val clockAndZone = module {
      single<Clock> { clock }
      single { TimeZoneProvider { TimeZone.UTC } }
    }
    endWorkFromTabsStarting()
    unloadModules(listOf(androidAppModule))
    loadModules(listOf(androidAppModule, clockAndZone, askingThrough(owner)))
  }
  private val lock = koin.get<BiometricAppLock>()

  @Before
  fun allowReminders() {
    grantNotifications(context)
    grantExactAlarms(context)
  }

  @Test
  fun aReminderFiresRepeatsAndTakeAllRecordsItsDoses() = withTabsLocked {
    fireNextAlarm(after = Duration.ZERO)
    fireNextAlarm(after = 10.minutes)
    awaitNextAlarm(after = 20.minutes)

    tap("Take all")

    assertTrue(awaitAnswers().all { it is Intake.Taken })
    awaitReminder(showing = false)
  }

  @Test
  fun snoozeBringsTheReminderBackAndSkipAllRecordsItsDoses() = withTabsLocked {
    fireNextAlarm(after = Duration.ZERO)
    tap("Snooze")
    awaitReminder(showing = false)
    fireNextAlarm(after = 30.minutes)

    tap("Skip all")

    assertTrue(awaitAnswers().all { it is Intake.Skipped })
    awaitReminder(showing = false)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  private fun Koin.endWorkFromTabsStarting() = runBlocking {
    val everyOtherJobEnding = get<ApplicationScope>().launch {
      val thisJob = coroutineContext.job
      checkNotNull(thisJob.parent).children.filter { it != thisJob }.toList().onEach { it.cancel() }.joinAll()
    }
    withTimeout(TIMEOUT_MILLIS) { everyOtherJobEnding.join() }
  }

  private fun withTabsLocked(test: () -> Unit) {
    lock.turnOnAs(owner)
    medicationsDue.forEach(::addMedication)
    lock.lock()

    test()

    assertTrue(lock.isLocked.value)
    assertEquals(listOf(Ask.Biometric), owner.asks.value)
  }

  private fun addMedication(name: String) = runBlocking<Unit> {
    koin.get<ScheduleRepository>().addMedicationWithSchedule(
      medication = Medication(name = name, form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(dueAt.time, Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = dueAt.date,
    )
  }

  private fun awaitNextAlarm(after: Duration) =
    compose.waitUntil("the next alarm is $after after the Doses", TIMEOUT_MILLIS) {
      alarmManager.nextAlarmClock?.triggerTime == (dueInstant + after).toEpochMilliseconds()
    }

  private fun fireNextAlarm(after: Duration) {
    awaitNextAlarm(after)
    clock.current = dueInstant + after
    checkNotNull(ReminderIntents.existingAlarmPendingIntent(context)).send()
    awaitReminder(showing = true)
  }

  private fun tap(action: String) =
    checkNotNull(shownReminder()).actions.single { it.title == action }.actionIntent.send()

  private fun awaitReminder(showing: Boolean) =
    compose.waitUntil("the Reminder is ${if (showing) "in" else "out of"} the shade", TIMEOUT_MILLIS) {
      (shownReminder() != null) == showing
    }

  private fun awaitAnswers(): List<Intake> {
    var intakes = emptyList<Intake>()
    compose.waitUntil("the Doses are answered", TIMEOUT_MILLIS) {
      intakes = runBlocking { koin.get<IntakeRepository>().getAll() }
      intakes.size == medicationsDue.size
    }
    return intakes
  }

  private fun shownReminder(): Notification? = notificationManager.activeNotifications
    .firstOrNull { it.id == ReminderIntents.notificationId(dueAt) }
    ?.notification

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
    val medicationsDue = listOf("Examplin", "Sampline")
  }
}
