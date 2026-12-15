package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import dev.marzahn.tabs.logic.model.ReminderGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.time.Clock
import kotlin.time.Instant

internal object TestReminderStrings : ReminderStrings {
  override fun medicationsDue(count: Int): String =
    if (count == 1) "1 medication due" else "$count medications due"

  override fun dueTime(formattedTime: String): String = "Due $formattedTime"

  override fun dueTimeSnoozed(formattedTime: String): String = "Due $formattedTime \u00b7 snoozed"

  override val actionTakeAll: String = "Take all"
  override val actionTake: String = "Take"
  override val actionSnooze: String = "Snooze"
  override val actionSkipAll: String = "Skip all"
  override val actionSkip: String = "Skip"
}

internal class FakeReminderTimeFormatter(
  var use24Hour: Boolean = true,
) : ReminderTimeFormatter {
  override fun format(time: LocalTime): String = if (use24Hour) {
    "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
  } else {
    val hour12 = when {
      time.hour == 0 -> 12
      time.hour > 12 -> time.hour - 12
      else -> time.hour
    }
    val period = if (time.hour < 12) "AM" else "PM"
    "$hour12:${time.minute.toString().padStart(2, '0')} $period"
  }
}

internal class FakeClock(var current: Instant) : Clock {
  override fun now(): Instant = current
}

internal class InMemoryReminderStateStore : ReminderStateStore {
  var reminders: List<ActiveReminder> = emptyList()

  override fun readAll(): List<ActiveReminder> = reminders

  override fun writeAll(reminders: List<ActiveReminder>) {
    this.reminders = reminders.toList()
  }
}

internal data class ScheduledAlarmCall(
  val triggerAtMillis: Long,
)

internal class FakeAlarmGateway(
  override var exactAlarmsAllowed: Boolean = true,
) : ReminderAlarmGateway {
  var scheduledAlarm: ScheduledAlarmCall? = null
  var cancelCount: Int = 0

  override fun schedule(triggerAtMillis: Long) {
    scheduledAlarm = ScheduledAlarmCall(triggerAtMillis)
  }

  override fun cancel() {
    scheduledAlarm = null
    cancelCount += 1
  }
}

internal data class ShownNotification(
  val group: ReminderGroup,
  val snoozed: Boolean,
  val alert: Boolean,
)

internal class FakeReminderNotifier(
  private val formatter: ReminderTextFormatter,
) : ReminderNotifier {
  val shown = mutableListOf<ShownNotification>()
  val cancelled = mutableListOf<LocalDateTime>()
  private val activeInShade = mutableMapOf<LocalDateTime, ReminderNotificationContent>()

  override fun ensureChannel() = Unit

  override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
    val content = formatter.format(group, snoozed)
    if (!alert && activeInShade[group.dueAt] == content) return
    shown.add(ShownNotification(group, snoozed, alert))
    activeInShade[group.dueAt] = content
  }

  override fun cancel(dueAt: LocalDateTime) {
    cancelled.add(dueAt)
    activeInShade.remove(dueAt)
  }

  fun clearShade() {
    activeInShade.clear()
  }
}

internal class FakeMedicationDao : MedicationDao {
  private var nextId = 1L
  private val items = mutableListOf<MedicationEntity>()
  private val state = MutableStateFlow<List<MedicationEntity>>(emptyList())

  override suspend fun insert(entity: MedicationEntity): Long {
    val id = nextId++
    items.add(entity.copy(id = id))
    state.value = items.toList()
    return id
  }

  override suspend fun getById(id: Long): MedicationEntity? = items.firstOrNull { it.id == id }

  override suspend fun getAll(): List<MedicationEntity> = items.toList()

  override fun observeAll(): Flow<List<MedicationEntity>> = state
}

internal class FakeScheduleDao : ScheduleDao {
  private var nextId = 1L
  private var nextTimeId = 1L
  private val schedules = mutableListOf<ScheduleEntity>()
  private val times = mutableListOf<ScheduleTimeEntity>()
  private val state = MutableStateFlow<List<ScheduleWithTimes>>(emptyList())

  override suspend fun insertMedication(entity: MedicationEntity): Long =
    error("Unexpected insertMedication in FakeScheduleDao")

  override suspend fun insertSchedule(entity: ScheduleEntity): Long {
    val id = nextId++
    schedules.add(entity.copy(id = id))
    refresh()
    return id
  }

  override suspend fun insertTimes(entities: List<ScheduleTimeEntity>) {
    entities.forEach { times.add(it.copy(id = nextTimeId++)) }
    refresh()
  }

  override suspend fun detachIntakesForSchedule(scheduleId: Long) = Unit

  override suspend fun deleteScheduleRow(id: Long) {
    schedules.removeAll { it.id == id }
    times.removeAll { it.scheduleId == id }
    refresh()
  }

  override suspend fun getById(id: Long): ScheduleWithTimes? =
    schedules.firstOrNull { it.id == id }?.let { withTimes(it) }

  override suspend fun getForMedication(medicationId: Long): List<ScheduleWithTimes> =
    schedules.filter { it.medicationId == medicationId }.map { withTimes(it) }

  override suspend fun getAll(): List<ScheduleWithTimes> = schedules.map { withTimes(it) }

  override fun observeAll(): Flow<List<ScheduleWithTimes>> = state

  private fun withTimes(schedule: ScheduleEntity): ScheduleWithTimes =
    ScheduleWithTimes(schedule, times.filter { it.scheduleId == schedule.id })

  private fun refresh() {
    state.value = schedules.map { withTimes(it) }
  }
}

internal class FakeIntakeDao : IntakeDao {
  private var nextId = 1L
  private val items = mutableListOf<IntakeEntity>()
  private val state = MutableStateFlow<List<IntakeEntity>>(emptyList())

  override suspend fun insert(entity: IntakeEntity): Long {
    val id = nextId++
    items.add(entity.copy(id = id))
    state.value = items.toList()
    return id
  }

  override suspend fun update(entity: IntakeEntity) {
    val index = items.indexOfFirst { it.id == entity.id }
    if (index >= 0) {
      items[index] = entity
      state.value = items.toList()
    }
  }

  override suspend fun deleteById(id: Long) {
    items.removeAll { it.id == id }
    state.value = items.toList()
  }

  override suspend fun deleteForDose(scheduleId: Long, scheduledAt: String) {
    items.removeAll { it.dose?.scheduleId == scheduleId && it.dose?.scheduledAt == scheduledAt }
    state.value = items.toList()
  }

  override suspend fun getById(id: Long): IntakeEntity? = items.firstOrNull { it.id == id }

  override suspend fun getForDose(scheduleId: Long, scheduledAt: String): IntakeEntity? =
    items.firstOrNull { it.dose?.scheduleId == scheduleId && it.dose?.scheduledAt == scheduledAt }

  override suspend fun getForScheduledRange(
    fromDate: String,
    toDateExclusive: String?,
  ): List<IntakeEntity> =
    items.filter {
      val scheduledAt = it.dose?.scheduledAt
      scheduledAt != null &&
        scheduledAt >= fromDate &&
        (toDateExclusive == null || scheduledAt < toDateExclusive)
    }

  override suspend fun getForMedication(medicationId: Long): List<IntakeEntity> =
    items.filter { it.medicationId == medicationId }

  override suspend fun getAll(): List<IntakeEntity> = items.toList()

  override fun observeAll(): Flow<List<IntakeEntity>> = state
}
