package dev.marzahn.tabs.android.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class ReminderLifecycleAlarmInstrumentedTest {
  @Test
  fun asNeededMedicationNeverSetsAlarm() = withIsolatedFixture {
    medicationRepository.add(
      Medication(
        name = "Samplex",
        strength = "500 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )

    assertNull(ReminderIntents.existingAlarmPendingIntent(context))
  }

  @Test
  fun editArchiveAndRestoreUpdateAlarmManagerAtOnce() = withIsolatedFixture {
    val firstDue = minuteOffset(now, INITIAL_OFFSET_MINUTES, zone)
    val editedDue = minuteOffset(now, EDITED_OFFSET_MINUTES, zone)
    val medication = medicationRepository.add(
      Medication(
        name = "Examplin",
        strength = "10 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
      ),
    )

    val schedule = scheduleRepository.add(
      medicationId = medication.id,
      times = listOf(ScheduleTime(time = firstDue.time, amount = Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = firstDue.date,
      endDate = null,
    )
    assertNotNull(ReminderIntents.existingAlarmPendingIntent(context))
    assertEquals(
      firstDue.toInstant(zone).toEpochMilliseconds(),
      alarmManager.nextAlarmClock?.triggerTime,
    )

    scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(ScheduleTime(time = editedDue.time, amount = Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = firstDue.date,
      endDate = null,
    )
    assertNotNull(ReminderIntents.existingAlarmPendingIntent(context))
    assertEquals(
      editedDue.toInstant(zone).toEpochMilliseconds(),
      alarmManager.nextAlarmClock?.triggerTime,
    )

    medicationRepository.archive(medication.id)
    assertNull(ReminderIntents.existingAlarmPendingIntent(context))

    medicationRepository.restore(medication.id)
    assertNotNull(ReminderIntents.existingAlarmPendingIntent(context))
    assertEquals(
      editedDue.toInstant(zone).toEpochMilliseconds(),
      alarmManager.nextAlarmClock?.triggerTime,
    )
  }

  @Test
  fun editedTimeFiresAndRemovedAndArchivedTimesDoNotWithCmdAlarm() = runBlocking {
    assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notificationManager = requireNotNull(context.getSystemService(NotificationManager::class.java))
    val realNotifier = AndroidReminderNotifier(
      context = context,
      formatter = ReminderTextFormatter(AndroidReminderStrings(context)),
    )
    realNotifier.ensureChannel()
    val latchingNotifier = LatchingReminderNotifier(realNotifier)
    val initialWallMs = System.currentTimeMillis()
    val initialElapsedMs = SystemClock.elapsedRealtime()
    notificationManager.cancelAll()

    withIsolatedFixture(
      clock = Clock.System,
      zone = TimeZone.currentSystemDefault(),
      notifier = latchingNotifier,
    ) {
      val overrideModule = module { single { coordinator } }
      loadKoinModules(overrideModule)
      try {
        val medication = medicationRepository.add(
          Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
        )
        verifyLifecycleWithCmdAlarm(
          notifier = latchingNotifier,
          medicationId = medication.id,
          initialNow = Instant.fromEpochMilliseconds(initialWallMs),
        )
      } finally {
        val restoredWallMs = initialWallMs + (SystemClock.elapsedRealtime() - initialElapsedMs)
        runShellCommand("cmd alarm set-time $restoredWallMs")
        loadKoinModules(remindersModule)
        notificationManager.cancelAll()
      }
    }
  }

  private suspend fun Fixture.verifyLifecycleWithCmdAlarm(
    notifier: LatchingReminderNotifier,
    medicationId: Long,
    initialNow: Instant,
  ) {
    val firstDue = minuteOffset(initialNow, INITIAL_OFFSET_MINUTES, zone)
    val editedDue = minuteOffset(initialNow, EDITED_OFFSET_MINUTES, zone)
    val firstDueMs = firstDue.toInstant(zone).toEpochMilliseconds()
    val editedDueMs = editedDue.toInstant(zone).toEpochMilliseconds()

    val schedule = scheduleRepository.add(
      medicationId = medicationId,
      times = listOf(ScheduleTime(time = firstDue.time, amount = Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = firstDue.date,
      endDate = null,
    )
    assertTrue(dumpsysAlarmForPackage(context.packageName).contains("origWhen $firstDueMs"))

    scheduleRepository.edit(
      scheduleId = schedule.id,
      times = listOf(ScheduleTime(time = editedDue.time, amount = Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = firstDue.date,
      endDate = null,
    )
    val afterEditDump = dumpsysAlarmForPackage(context.packageName)
    assertFalse(afterEditDump.contains("origWhen $firstDueMs"))
    assertTrue(afterEditDump.contains("origWhen $editedDueMs"))

    runShellCommand("cmd alarm set-time ${firstDueMs + CLOCK_LEAD_MS}")
    assertFalse(notifier.wasShown(firstDue))

    val repeatAtMs = (editedDue.toInstant(zone) + ReminderCoordinator.REPEAT_INTERVAL).toEpochMilliseconds()
    val nextDayEditedDueMs = LocalDateTime(editedDue.date.plus(1, DateTimeUnit.DAY), editedDue.time)
      .toInstant(zone)
      .toEpochMilliseconds()

    runShellCommand("cmd alarm set-time ${editedDueMs - CLOCK_LEAD_MS}")
    val firedDueAt = withTimeout(CONDITION_TIMEOUT_MS) { notifier.awaitShown() }
    assertEquals(editedDue, firedDueAt)
    assertFalse(notifier.wasShown(firstDue))

    medicationRepository.archive(medicationId)
    val cancelledDueAt = withTimeout(CONDITION_TIMEOUT_MS) { notifier.awaitCancelled() }
    assertEquals(editedDue, cancelledDueAt)
    val afterArchiveDump = dumpsysAlarmForPackage(context.packageName)
    assertFalse(afterArchiveDump.contains("origWhen $repeatAtMs"))
    assertFalse(afterArchiveDump.contains("origWhen $nextDayEditedDueMs"))

    medicationRepository.restore(medicationId)
    assertTrue(dumpsysAlarmForPackage(context.packageName).contains("origWhen $nextDayEditedDueMs"))
  }

  private fun withIsolatedFixture(
    clock: Clock = FixedClock(Clock.System.now()),
    zone: TimeZone = TimeZone.UTC,
    notifier: ReminderNotifier = NoOpReminderNotifier,
    block: suspend Fixture.() -> Unit,
  ) = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow")
    }
    val alarmGateway = AndroidAlarmGateway(context)
    val database = buildTabsDatabase(Room.inMemoryDatabaseBuilder<TabsDatabase>(context))
    alarmGateway.cancel()
    try {
      createFixture(context, alarmGateway, database, clock, zone, notifier).block()
    } finally {
      alarmGateway.cancel()
      database.close()
    }
  }

  private fun createFixture(
    context: Context,
    alarmGateway: AndroidAlarmGateway,
    database: TabsDatabase,
    clock: Clock,
    zone: TimeZone,
    notifier: ReminderNotifier,
  ): Fixture {
    val alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java))
    val timeZoneProvider = TimeZoneProvider { zone }
    val tx = RoomTransactionRunner(database)
    val versioning = ScheduleVersioning(database.scheduleDao())
    lateinit var doses: Doses
    lateinit var intakeRepository: IntakeRepository
    val coordinator = ReminderCoordinator(
      doses = lazy { doses },
      intakeRepository = lazy { intakeRepository },
      clock = clock,
      timeZoneProvider = timeZoneProvider,
      stateStore = InMemoryReminderStateStore(),
      alarmGateway = alarmGateway,
      notifier = notifier,
    )
    val medicationRepository = MedicationRepository(
      database.medicationDao(),
      versioning,
      database.intakeDao(),
      tx,
      coordinator,
      clock,
    )
    val scheduleRepository = ScheduleRepository(
      database.scheduleDao(),
      versioning,
      database.medicationDao(),
      tx,
      coordinator,
      clock,
      timeZoneProvider,
    )
    intakeRepository = IntakeRepository(
      database.intakeDao(),
      database.scheduleDao(),
      coordinator,
      clock,
      timeZoneProvider,
    )
    doses = Doses(medicationRepository, scheduleRepository, intakeRepository, clock, timeZoneProvider)
    return Fixture(
      context = context,
      alarmManager = alarmManager,
      now = clock.now(),
      zone = zone,
      coordinator = coordinator,
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
    )
  }

  private fun minuteOffset(
    now: Instant,
    offsetMinutes: Long,
    zone: TimeZone,
  ): LocalDateTime =
    (now + offsetMinutes.minutes).toLocalDateTime(zone).let {
      LocalDateTime(it.date, LocalTime(it.hour, it.minute))
    }

  private class Fixture(
    val context: Context,
    val alarmManager: AlarmManager,
    val now: Instant,
    val zone: TimeZone,
    val coordinator: ReminderCoordinator,
    val medicationRepository: MedicationRepository,
    val scheduleRepository: ScheduleRepository,
  )

  private class FixedClock(private val instant: Instant) : Clock {
    override fun now(): Instant = instant
  }

  private class InMemoryReminderStateStore : ReminderStateStore {
    private var reminders: List<ActiveReminder> = emptyList()

    override fun readAll(): List<ActiveReminder> = reminders

    override fun writeAll(reminders: List<ActiveReminder>) {
      this.reminders = reminders
    }
  }

  private class LatchingReminderNotifier(
    private val delegate: ReminderNotifier,
  ) : ReminderNotifier {
    private val shown = Channel<LocalDateTime>(Channel.UNLIMITED)
    private val cancelled = Channel<LocalDateTime>(Channel.UNLIMITED)
    private val shownHistory = CopyOnWriteArrayList<LocalDateTime>()

    override fun ensureChannel() = delegate.ensureChannel()

    override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
      delegate.show(group, snoozed, alert)
      shownHistory.add(group.dueAt)
      shown.trySend(group.dueAt)
    }

    override fun cancel(dueAt: LocalDateTime) {
      delegate.cancel(dueAt)
      cancelled.trySend(dueAt)
    }

    suspend fun awaitShown(): LocalDateTime = shown.receive()

    suspend fun awaitCancelled(): LocalDateTime = cancelled.receive()

    fun wasShown(dueAt: LocalDateTime): Boolean = dueAt in shownHistory
  }

  private object NoOpReminderNotifier : ReminderNotifier {
    override fun ensureChannel() = Unit
    override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) = Unit
    override fun cancel(dueAt: LocalDateTime) = Unit
  }

  private fun dumpsysAlarmForPackage(packageName: String): String =
    runShellCommand("dumpsys alarm")
      .lineSequence()
      .filter { it.contains("RTC_WAKEUP") && it.contains(packageName) }
      .joinToString("\n")

  private fun runShellCommand(command: String): String =
    InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command).use { pfd ->
      pfd.fileDescriptor.let { fd ->
        java.io.FileInputStream(fd).bufferedReader().use { it.readText() }
      }
    }

  private companion object {
    const val INITIAL_OFFSET_MINUTES = 20L
    const val EDITED_OFFSET_MINUTES = 45L
    const val CLOCK_LEAD_MS = 1_500L
    const val CONDITION_TIMEOUT_MS = 10_000L
  }
}
