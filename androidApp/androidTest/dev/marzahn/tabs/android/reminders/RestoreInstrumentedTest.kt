package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.grantExactAlarms
import dev.marzahn.tabs.android.grantNotifications
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.backup.RestoreResult
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.doses.truncateToMinute
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@RunWith(AndroidJUnit4::class)
class RestoreInstrumentedTest {
  private val koin = GlobalContext.get()
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val notificationManager = context.getSystemService(NotificationManager::class.java)
  private val clock = koin.get<Clock>()
  private val zone = koin.get<TimeZoneProvider>().current()
  private val medications = koin.get<MedicationRepository>()
  private val backups = koin.get<BackupFiles>()
  private val file = File(context.cacheDir, "restore.tabsbackup")
  private val schedulesSavedAnHourAgo = ScheduleRepository(
    scheduleDao = koin.get(),
    scheduleVersioning = koin.get(),
    medicationDao = koin.get(),
    transactionRunner = koin.get(),
    reminderScheduler = koin.get(),
    clock = object : Clock {
      override fun now() = clock.now() - 1.hours
    },
    timeZoneProvider = koin.get(),
  )

  @Before
  fun allowReminders() {
    grantNotifications(context)
    grantExactAlarms(context)
  }

  @After
  fun leaveNoScreenWithReplacedData() =
    koin.get<ScreenWrites>().run { onlyRestoredDataIsOnScreen(lastRestoreId.value) }

  @Test
  fun aRestoreBringsTheSavedMedicationsBackClearsTheShadeAndSetsTheNextAlarm() = runBlocking {
    val dueAt = minuteIn(5.minutes)
    addScheduledMedication("Examplin", dueAt)
    backups.create(password = null) { file.outputStream() }
    addScheduledMedication("Sampline", dueAt)
    showReminder(dueAt)

    restoreFile()

    assertEquals(listOf("Examplin"), medications.getAll().map { it.name })
    waitForShade { isEmpty() }
    val mark = koin.get<ReminderStateStore>().readMark()
    assertTrue(mark.restoreId != RestoreMark().restoreId)
    assertNull(mark.resetStep)
    val nextAlarm = context.getSystemService(AlarmManager::class.java).nextAlarmClock
    assertEquals(dueAt.toInstant(zone).toEpochMilliseconds(), nextAlarm.triggerTime)
  }

  @Test
  fun takeOnAReminderShownAfterARestoreRecordsTheDoseAsTaken() = runBlocking {
    val dueAt = minuteIn(Duration.ZERO)
    addScheduledMedication("Examplin", dueAt)
    backups.create(password = null) { file.outputStream() }
    restoreFile()
    val reminderId = ReminderIntents.notificationId(dueAt)
    waitForShade { contains(reminderId) }

    val reminder = notificationManager.activeNotifications.single { it.id == reminderId }.notification
    reminder.actions.first().actionIntent.send()

    val answer = withTimeout(TIMEOUT_MILLIS) {
      val intakes = koin.get<IntakeRepository>()
      intakes.observeChanges().map { intakes.getAll() }.first { it.isNotEmpty() }.single()
    }
    assertTrue(answer is Intake.Taken)
    assertEquals(dueAt, answer.dose?.scheduledAt)
  }

  private fun minuteIn(wait: Duration): LocalDateTime = truncateToMinute(clock.now() + wait).toLocalDateTime(zone)

  private suspend fun addScheduledMedication(name: String, dueAt: LocalDateTime) {
    val saved = medications.add(Medication(name = name, form = MedicationForm.Tablet, unit = "tablet"))
    schedulesSavedAnHourAgo.add(
      medicationId = saved.id,
      times = listOf(ScheduleTime(time = dueAt.time, amount = Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = dueAt.date,
    )
  }

  private suspend fun restoreFile() {
    val opened = backups.open({ file.inputStream() }, password = null) as BackupOpenResult.Opened
    assertEquals(RestoreResult.Restored, backups.restore(opened.backup))
  }

  private suspend fun showReminder(dueAt: LocalDateTime) {
    val fireAt = dueAt.toInstant(zone)
    val group = ReminderGroup(dueAt = dueAt, fireAt = fireAt, doses = koin.get<Doses>().dueAt(fireAt, zone))
    koin.get<ReminderNotifier>().show(group, snoozed = false, alert = false)
    waitForShade { contains(ReminderIntents.notificationId(dueAt)) }
  }

  private suspend fun waitForShade(isAsExpected: List<Int>.() -> Boolean) = withTimeout(TIMEOUT_MILLIS) {
    while (!notificationManager.activeNotifications.map { it.id }.isAsExpected()) delay(POLL_MILLIS)
  }

  private companion object {
    const val TIMEOUT_MILLIS = 10_000L
    const val POLL_MILLIS = 50L
  }
}
