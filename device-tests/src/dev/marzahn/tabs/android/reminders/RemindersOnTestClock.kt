package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ApplicationProvider
import dev.marzahn.tabs.android.di.ApplicationScope
import dev.marzahn.tabs.android.di.androidAppModule
import dev.marzahn.tabs.android.grantExactAlarms
import dev.marzahn.tabs.android.grantNotifications
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.ScheduleTime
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
import org.koin.core.Koin
import org.koin.core.context.GlobalContext
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class RemindersOnTestClock(private val compose: ComposeTestRule, vararg replacements: Module) {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val notificationManager = context.getSystemService(NotificationManager::class.java)
  private val alarmManager = context.getSystemService(AlarmManager::class.java)

  val dueAt = Clock.System.todayIn(TimeZone.UTC).plus(1, DateTimeUnit.DAY).atTime(LocalTime(8, 0))
  private val dueInstant = dueAt.toInstant(TimeZone.UTC)
  private val clock = SettableClock(dueInstant - 1.minutes)
  val koin: Koin = GlobalContext.get()

  init {
    val clockAndZone = module {
      single<Clock> { clock }
      single { TimeZoneProvider { TimeZone.UTC } }
    }
    koin.endWorkFromTabsStarting()
    koin.unloadModules(listOf(androidAppModule))
    koin.loadModules(listOf(androidAppModule, clockAndZone) + replacements)
    grantNotifications(context)
    grantExactAlarms(context)
  }

  fun addMedicationDue(medication: Medication, amount: String) = runBlocking<Unit> {
    koin.get<ScheduleRepository>().addMedicationWithSchedule(
      medication = medication,
      times = listOf(ScheduleTime(dueAt.time, Amount.parse(amount))),
      dayPattern = DayPattern.Daily,
      startDate = dueAt.date,
    )
  }

  fun awaitNextAlarm(after: Duration) =
    compose.waitUntil("the next alarm is $after after the Doses", TIMEOUT_MILLIS) {
      alarmManager.nextAlarmClock?.triggerTime == (dueInstant + after).toEpochMilliseconds()
    }

  fun fireNextAlarm(after: Duration): Notification {
    awaitNextAlarm(after)
    clock.current = dueInstant + after
    checkNotNull(ReminderIntents.existingAlarmPendingIntent(context)).send()
    return awaitShown()
  }

  fun tap(action: String) =
    awaitShown().actions.single { it.title == action }.actionIntent.send()

  fun awaitGone() = compose.waitUntil("the Reminder is out of the shade", TIMEOUT_MILLIS) { shown() == null }

  private fun awaitShown(): Notification {
    compose.waitUntil("the Reminder is in the shade", TIMEOUT_MILLIS) { shown() != null }
    return checkNotNull(shown())
  }

  private fun shown(): Notification? = notificationManager.activeNotifications
    .firstOrNull { it.id == ReminderIntents.notificationId(dueAt) }
    ?.notification

  private class SettableClock(@Volatile var current: Instant) : Clock {
    override fun now(): Instant = current
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L

    @OptIn(ExperimentalCoroutinesApi::class)
    fun Koin.endWorkFromTabsStarting() = runBlocking {
      val everyOtherJobEnding = get<ApplicationScope>().launch {
        val thisJob = coroutineContext.job
        checkNotNull(thisJob.parent).children.filter { it != thisJob }.toList().onEach { it.cancel() }.joinAll()
      }
      withTimeout(TIMEOUT_MILLIS) { everyOtherJobEnding.join() }
    }
  }
}
