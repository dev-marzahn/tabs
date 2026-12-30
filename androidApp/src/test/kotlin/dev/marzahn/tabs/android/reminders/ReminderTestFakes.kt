package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.ScheduleEntity
import dev.marzahn.tabs.logic.database.ScheduleTimeEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import dev.marzahn.tabs.logic.database.StockEntity
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

internal object TestReminderStrings : ReminderStrings {
  override fun medicationsDue(count: Int): String =
    if (count == 1) "1 medication due" else "$count medications due"

  override fun dueTime(formattedTime: String): String = "Due $formattedTime"

  override fun dueTimeSnoozed(formattedTime: String): String = "Due $formattedTime \u00b7 snoozed"

  override fun namedDose(medication: String, amount: String): String = "$medication, $amount"

  override fun moreDoses(count: Int): String = "and $count more"

  override val actionTakeAll: String = "Take all"
  override val actionTake: String = "Take"
  override val actionSnooze: String = "Snooze"
  override val actionSkipAll: String = "Skip all"
  override val actionSkip: String = "Skip"
}

internal class FakeClock(var current: Instant) : Clock {
  var advancePerRead: Duration = Duration.ZERO

  override fun now(): Instant = current.also { current += advancePerRead }
}

internal fun shownBeforeAnyRestore(dueAt: LocalDateTime) = ShownReminder(dueAt, restoreId = 0)

internal suspend fun ReminderCoordinator.onTakeAll(dueAt: LocalDateTime) =
  onAction(shownBeforeAnyRestore(dueAt), ReminderAction.TakeAll)

internal suspend fun ReminderCoordinator.onSkipAll(dueAt: LocalDateTime) =
  onAction(shownBeforeAnyRestore(dueAt), ReminderAction.SkipAll)

internal suspend fun ReminderCoordinator.onSnooze(dueAt: LocalDateTime) =
  onAction(shownBeforeAnyRestore(dueAt), ReminderAction.Snooze)

internal suspend fun ReminderCoordinator.onDismissed(dueAt: LocalDateTime) =
  onAction(shownBeforeAnyRestore(dueAt), ReminderAction.Dismiss)

internal class InMemoryReminderStateStorage(
  var raw: String? = null,
  private var rawMark: String? = null,
) : ReminderStateStorage {
  var isFull = false
  private var rawNextAlarm: RawNextAlarm? = null
  private var takenOverChange: Int? = null

  override fun readRaw(): String? = raw

  override fun writeRaw(value: String) {
    raw = value
  }

  override fun clear() {
    raw = null
  }

  override fun readRawMark(): String? = rawMark

  override fun writeRawMark(value: String) {
    rawMark = value
  }

  override fun readRawNextAlarm(): RawNextAlarm? = rawNextAlarm

  override fun writeRawNextAlarm(value: RawNextAlarm?) {
    rawNextAlarm = value
  }

  override fun readTakenOverChange(): Int? = takenOverChange

  override fun writeTakenOverChange(changeId: Int) {
    takenOverChange = changeId
  }

  override fun commit(rawMark: String, rawReminders: String): Boolean {
    writeRawMark(rawMark)
    writeRaw(rawReminders)
    return commitEarlierWrites()
  }

  override fun commitEarlierWrites(): Boolean = !isFull
}

internal data class ScheduledAlarmCall(
  val triggerAtMillis: Long,
)

internal class FakeAlarmGateway(
  override var exactAlarmsAllowed: Boolean = true,
) : ReminderAlarmGateway {
  var scheduledAlarm: ScheduledAlarmCall? = null
  var cancelCount: Int = 0
  var isRefusing: Boolean = false

  override fun schedule(triggerAtMillis: Long) {
    check(!isRefusing) { "The alarm was refused" }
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
  private val areNamesShown: () -> Boolean,
  var use24Hour: Boolean = true,
) : ReminderNotifier {
  val shown = mutableListOf<ShownNotification>()
  val cancelled = mutableListOf<LocalDateTime>()
  private val activeInShade = mutableMapOf<LocalDateTime, ReminderNotificationContent>()

  override fun ensureChannel() = Unit

  override fun show(group: ReminderGroup, snoozed: Boolean, alert: Boolean) {
    val content = formatter.format(group, snoozed, use24Hour, areNamesShown(), fontScale = 1f)
    if (!alert && activeInShade[group.dueAt] == content) return
    shown.add(ShownNotification(group, snoozed, alert))
    activeInShade[group.dueAt] = content
  }

  override fun cancel(dueAt: LocalDateTime) {
    cancelled.add(dueAt)
    activeInShade.remove(dueAt)
  }

  override fun cancelAll() = clearShade()

  override fun isShowing(dueAt: LocalDateTime): Boolean = dueAt in activeInShade

  fun namesShowing(): List<String?> = activeInShade.values.map { it.namedDoses?.collapsed }

  fun showing(): Set<LocalDateTime> = activeInShade.keys.toSet()

  fun clearShade() {
    activeInShade.clear()
  }
}

internal class FakeMedicationDao : MedicationDao {
  override fun observeWithSchedules(): Nothing = error("Not used by reminders")

  private var nextId = 1L
  private val items = mutableListOf<MedicationEntity>()
  private val state = MutableStateFlow<List<MedicationEntity>>(emptyList())

  override suspend fun insert(entity: MedicationEntity): Long {
    val id = nextId++
    items.add(entity.copy(id = id))
    state.value = items.toList()
    return id
  }

  override suspend fun updateDetails(
    id: Long,
    name: String,
    strength: String?,
    form: MedicationForm,
    unit: String,
  ) {
    val index = items.indexOfFirst { it.id == id }
    if (index >= 0) {
      items[index] = items[index].copy(name = name, strength = strength, form = form, unit = unit)
      state.value = items.toList()
    }
  }

  override suspend fun updateArchivedAt(id: Long, archivedAtEpochMillis: Long?) {
    val index = items.indexOfFirst { it.id == id }
    if (index >= 0) {
      items[index] = items[index].copy(archivedAtEpochMillis = archivedAtEpochMillis)
      state.value = items.toList()
    }
  }

  override suspend fun deleteById(id: Long) {
    items.removeAll { it.id == id }
    state.value = items.toList()
  }

  override suspend fun getById(id: Long): MedicationEntity? = items.firstOrNull { it.id == id }

  override suspend fun getAll(): List<MedicationEntity> = items.toList()

  override fun observeAll(): Flow<List<MedicationEntity>> = state

  override fun observeActive(): Flow<List<MedicationEntity>> =
    state.map { list -> list.filter { it.archivedAtEpochMillis == null } }

  override fun observeArchived(): Flow<List<MedicationEntity>> =
    state.map { list -> list.filter { it.archivedAtEpochMillis != null } }
}

internal class FakeScheduleDao : ScheduleDao {
  private var nextId = 1L
  private var nextTimeId = 1L
  private val schedules = mutableListOf<ScheduleEntity>()
  private val times = mutableListOf<ScheduleTimeEntity>()
  private val state = MutableStateFlow<List<ScheduleWithTimes>>(emptyList())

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

  override suspend fun retainUnit(medicationId: Long, unit: String) {
    schedules.replaceAll { schedule ->
      if (schedule.medicationId == medicationId && schedule.retainedUnit == null) {
        schedule.copy(retainedUnit = unit)
      } else {
        schedule
      }
    }
    refresh()
  }

  override suspend fun closeScheduleForEdit(scheduleId: Long, effectiveUntilEpochMillis: Long) {
    val index = schedules.indexOfFirst { it.id == scheduleId }
    if (index >= 0) {
      schedules[index] = schedules[index].copy(
        effectiveUntilEpochMillis = effectiveUntilEpochMillis,
        closedByArchive = false,
      )
      refresh()
    }
  }

  override suspend fun closeActiveForArchive(medicationId: Long, effectiveUntilEpochMillis: Long) {
    schedules.forEachIndexed { index, entity ->
      if (entity.medicationId == medicationId && entity.effectiveUntilEpochMillis == null) {
        schedules[index] = entity.copy(
          effectiveUntilEpochMillis = effectiveUntilEpochMillis,
          closedByArchive = true,
        )
      }
    }
    refresh()
  }

  override suspend fun deleteForMedication(medicationId: Long) {
    val ids = schedules.filter { it.medicationId == medicationId }.mapTo(mutableSetOf()) { it.id }
    schedules.removeAll { it.medicationId == medicationId }
    times.removeAll { it.scheduleId in ids }
    refresh()
  }

  override suspend fun getActiveForMedication(medicationId: Long): ScheduleWithTimes? =
    schedules.lastOrNull {
      it.medicationId == medicationId && it.effectiveUntilEpochMillis == null
    }?.let { withTimes(it) }

  override suspend fun getLastArchivedForMedication(medicationId: Long): ScheduleWithTimes? =
    schedules.lastOrNull {
      it.medicationId == medicationId && it.closedByArchive
    }?.let { withTimes(it) }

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
  var insertGate: CompletableDeferred<Unit>? = null

  override suspend fun insert(entity: IntakeEntity): Long {
    insertGate?.await()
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

  override suspend fun countForMedication(medicationId: Long): Int =
    items.count { it.medicationId == medicationId }

  override suspend fun getUnscheduledInRange(
    fromEpochMillis: Long,
    toEpochMillisExclusive: Long,
  ): List<IntakeEntity> =
    items.filter {
      it.dose == null &&
        it.recordedAtEpochMillis >= fromEpochMillis &&
        it.recordedAtEpochMillis < toEpochMillisExclusive
    }

  override suspend fun getForMedication(medicationId: Long): List<IntakeEntity> =
    items.filter { it.medicationId == medicationId }

  override suspend fun getAll(): List<IntakeEntity> = items.toList()

  override fun observeAll(): Flow<List<IntakeEntity>> = state

  override suspend fun getStock(medicationId: Long): StockEntity? = null
}
