package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class ReminderWorkInstrumentedTest {
  @Test
  fun alarmAndActionBroadcastsExecuteCoordinatorThroughRunReminderWork() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    val fireAt = Instant.parse("2026-12-15T08:00:00Z")
    val fixture = createFixture(context, fireAt)

    loadKoinModules(module { single { fixture.coordinator } })
    try {
      val medication = fixture.medicationRepository.add(
        Medication(
          name = "Examplin",
          strength = "10 mg",
          form = MedicationForm.Tablet,
          unit = "tablet",
        ),
      )
      fixture.scheduleRepository.add(
        medicationId = medication.id,
        times = listOf(ScheduleTime(time = LocalTime(8, 0), amount = Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 12, 15),
        endDate = null,
      )

      context.sendBroadcast(
        Intent(context, ReminderAlarmReceiver::class.java).apply {
          action = ReminderIntents.ACTION_ALARM_FIRED
          putExtra(ReminderIntents.EXTRA_SCHEDULED_FIRE_AT_MILLIS, fireAt.toEpochMilliseconds())
        },
      )
      assertEquals(dueAt, withTimeout(TIMEOUT_MS) { fixture.notifier.shown.receive() })

      context.sendBroadcast(
        Intent(context, ReminderActionReceiver::class.java).apply {
          action = ReminderIntents.ACTION_DISMISSED
          putExtra(ReminderIntents.EXTRA_DUE_AT_ISO, dueAt.toString())
        },
      )
      assertEquals(dueAt, withTimeout(TIMEOUT_MS) { fixture.notifier.cancelled.receive() })
    } finally {
      loadKoinModules(remindersModule)
      fixture.database.close()
    }
  }

  private fun createFixture(context: Context, fireAt: Instant): Fixture {
    val clock = object : Clock {
      override fun now(): Instant = fireAt
    }
    val zoneProvider = TimeZoneProvider { TimeZone.UTC }
    val notifier = RecordingNotifier()
    val database = buildTabsDatabase(Room.inMemoryDatabaseBuilder<TabsDatabase>(context))
    val tx = RoomTransactionRunner(database)
    val versioning = ScheduleVersioning(database.scheduleDao())
    lateinit var doses: Doses
    lateinit var intakeRepository: IntakeRepository
    val coordinator = ReminderCoordinator(
      doses = lazy { doses },
      intakeRepository = lazy { intakeRepository },
      clock = clock,
      timeZoneProvider = zoneProvider,
      stateStore = MemoryStateStore(),
      alarmGateway = NoOpAlarmGateway(),
      notifier = notifier,
    )
    val medicationRepository = MedicationRepository(
      database.medicationDao(),
      database.stockDao(),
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
      zoneProvider,
    )
    intakeRepository = IntakeRepository(
      database.intakeDao(),
      database.scheduleDao(),
      coordinator,
      clock,
      zoneProvider,
    )
    doses = Doses(medicationRepository, scheduleRepository, intakeRepository, clock, zoneProvider)
    return Fixture(database, coordinator, medicationRepository, scheduleRepository, notifier)
  }

  private class Fixture(
    val database: TabsDatabase,
    val coordinator: ReminderCoordinator,
    val medicationRepository: MedicationRepository,
    val scheduleRepository: ScheduleRepository,
    val notifier: RecordingNotifier,
  )

  private class RecordingNotifier : ReminderNotifier {
    val shown = Channel<LocalDateTime>(Channel.UNLIMITED)
    val cancelled = Channel<LocalDateTime>(Channel.UNLIMITED)

    override fun ensureChannel() = Unit

    override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
      shown.trySend(group.dueAt)
    }

    override fun cancel(dueAt: LocalDateTime) {
      cancelled.trySend(dueAt)
    }
  }

  private class MemoryStateStore : ReminderStateStore {
    private var reminders: List<ActiveReminder> = emptyList()

    override fun readAll(): List<ActiveReminder> = reminders

    override fun writeAll(reminders: List<ActiveReminder>) {
      this.reminders = reminders
    }
  }

  private class NoOpAlarmGateway : ReminderAlarmGateway {
    override val exactAlarmsAllowed: Boolean = true
    override fun schedule(triggerAtMillis: Long) = Unit
    override fun cancel() = Unit
  }

  private companion object {
    const val TIMEOUT_MS = 10_000L
  }
}
