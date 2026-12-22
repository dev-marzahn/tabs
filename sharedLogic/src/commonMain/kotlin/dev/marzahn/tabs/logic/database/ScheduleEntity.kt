package dev.marzahn.tabs.logic.database

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleClosed
import dev.marzahn.tabs.logic.model.ScheduleTime
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import kotlin.time.Instant

@Entity(
  tableName = "schedules",
  foreignKeys = [
    ForeignKey(
      entity = MedicationEntity::class,
      parentColumns = ["id"],
      childColumns = ["medication_id"],
      onDelete = ForeignKey.RESTRICT,
    ),
  ],
  indices = [Index(value = ["medication_id"])],
)
data class ScheduleEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  @ColumnInfo(name = "medication_id")
  val medicationId: Long,
  @ColumnInfo(name = "day_pattern_type")
  val dayPatternType: String,
  @ColumnInfo(name = "weekdays_iso")
  val weekdaysIso: String?,
  @ColumnInfo(name = "interval_days")
  val intervalDays: Int?,
  @ColumnInfo(name = "start_date")
  val startDate: String,
  @ColumnInfo(name = "end_date")
  val endDate: String?,
  @ColumnInfo(name = "effective_from_epoch_millis")
  val effectiveFromEpochMillis: Long,
  @ColumnInfo(name = "effective_until_epoch_millis")
  val effectiveUntilEpochMillis: Long? = null,
  @ColumnInfo(name = "closed_by_archive", defaultValue = "0")
  val closedByArchive: Boolean = false,
  @ColumnInfo(name = "pattern_anchor_date")
  val patternAnchorDate: String? = null,
  @ColumnInfo(name = "retained_unit")
  val retainedUnit: String? = null,
)

@Entity(
  tableName = "schedule_times",
  foreignKeys = [
    ForeignKey(
      entity = ScheduleEntity::class,
      parentColumns = ["id"],
      childColumns = ["schedule_id"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["schedule_id"]),
    Index(value = ["schedule_id", "hour", "minute"], unique = true),
  ],
)
data class ScheduleTimeEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  @ColumnInfo(name = "schedule_id")
  val scheduleId: Long,
  val hour: Int,
  val minute: Int,
  val amount: String,
)

data class ScheduleWithTimes(
  @Embedded
  val schedule: ScheduleEntity,
  @Relation(
    parentColumn = "id",
    entityColumn = "schedule_id",
  )
  val times: List<ScheduleTimeEntity>,
)

private const val PATTERN_DAILY = "DAILY"
private const val PATTERN_WEEKDAYS = "WEEKDAYS"
private const val PATTERN_EVERY_N_DAYS = "EVERY_N_DAYS"

internal fun ScheduleWithTimes.toDomain(): Schedule {
  val effectiveFrom = Instant.fromEpochMilliseconds(schedule.effectiveFromEpochMillis)
  val endNoEarlierThanStart = schedule.effectiveUntilEpochMillis
    ?.let { maxOf(Instant.fromEpochMilliseconds(it), effectiveFrom) }
  val closed = when {
    endNoEarlierThanStart != null && schedule.closedByArchive -> ScheduleClosed.ByArchive(endNoEarlierThanStart)
    endNoEarlierThanStart != null -> ScheduleClosed.ByEdit(endNoEarlierThanStart)
    schedule.closedByArchive -> error(
      "Schedule ${schedule.id} is marked closed by archive without an end instant",
    )
    else -> null
  }
  return Schedule(
    id = schedule.id,
    medicationId = schedule.medicationId,
    times = times
      .sortedWith(compareBy<ScheduleTimeEntity> { it.hour }.thenBy { it.minute })
      .map { ScheduleTime(LocalTime(it.hour, it.minute), Amount.parse(it.amount)) },
    dayPattern = decodeDayPattern(schedule),
    startDate = LocalDate.parse(schedule.startDate),
    endDate = schedule.endDate?.let(LocalDate::parse),
    effectiveFrom = effectiveFrom,
    closed = closed,
    patternAnchorDate = schedule.patternAnchorDate?.let(LocalDate::parse),
    retainedUnit = schedule.retainedUnit,
  )
}

internal fun Schedule.toEntity(): ScheduleEntity {
  val (patternType, weekdaysIso, intervalDays) = encodeDayPattern(dayPattern)
  return ScheduleEntity(
    id = id,
    medicationId = medicationId,
    dayPatternType = patternType,
    weekdaysIso = weekdaysIso,
    intervalDays = intervalDays,
    startDate = startDate.toString(),
    endDate = endDate?.toString(),
    effectiveFromEpochMillis = effectiveFrom.toEpochMilliseconds(),
    effectiveUntilEpochMillis = closed?.at?.toEpochMilliseconds(),
    closedByArchive = closed is ScheduleClosed.ByArchive,
    patternAnchorDate = patternAnchorDate?.toString(),
    retainedUnit = retainedUnit,
  )
}

internal fun Schedule.toTimeEntities(scheduleId: Long): List<ScheduleTimeEntity> =
  times.map { scheduleTime ->
    ScheduleTimeEntity(
      scheduleId = scheduleId,
      hour = scheduleTime.time.hour,
      minute = scheduleTime.time.minute,
      amount = scheduleTime.amount.toDecimalString(),
    )
  }

private fun encodeDayPattern(dayPattern: DayPattern): Triple<String, String?, Int?> =
  when (dayPattern) {
    DayPattern.Daily -> Triple(PATTERN_DAILY, null, null)
    is DayPattern.Weekdays -> Triple(
      PATTERN_WEEKDAYS,
      dayPattern.days.map { it.isoDayNumber }.sorted().joinToString(","),
      null,
    )
    is DayPattern.EveryNDays -> Triple(PATTERN_EVERY_N_DAYS, null, dayPattern.intervalDays)
  }

private fun decodeDayPattern(entity: ScheduleEntity): DayPattern =
  when (entity.dayPatternType) {
    PATTERN_DAILY -> DayPattern.Daily
    PATTERN_WEEKDAYS -> {
      val isoNumbers = requireNotNull(entity.weekdaysIso) {
        "Missing weekdays for schedule ${entity.id}"
      }
      val days = isoNumbers.split(',').map { DayOfWeek(it.toInt()) }.toSet()
      DayPattern.Weekdays(days)
    }
    PATTERN_EVERY_N_DAYS -> {
      val interval = requireNotNull(entity.intervalDays) {
        "Missing intervalDays for schedule ${entity.id}"
      }
      DayPattern.EveryNDays(interval)
    }
    else -> error("Unknown day pattern '${entity.dayPatternType}' for schedule ${entity.id}")
  }
