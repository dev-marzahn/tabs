package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.IntakeDao
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.ScheduleDao
import dev.marzahn.tabs.logic.database.StockDao
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.reminders.ShownReminders
import dev.marzahn.tabs.logic.reminders.tryRefresh
import dev.marzahn.tabs.logic.reminders.tryReschedule
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

data class ScheduleEditData(
  val times: List<ScheduleTime>,
  val dayPattern: DayPattern,
  val startDate: LocalDate,
  val endDate: LocalDate?,
)

sealed interface SaveMedicationEditResult {
  data class Saved(
    val medication: Medication,
    val reminderScheduled: Boolean,
  ) : SaveMedicationEditResult

  data object Gone : SaveMedicationEditResult
}

@Suppress("LongParameterList")
class MedicationEditor(
  private val medicationDao: MedicationDao,
  private val stockDao: StockDao,
  private val scheduleDao: ScheduleDao,
  private val shownReminders: ShownReminders,
  private val scheduleVersioning: ScheduleVersioning,
  private val intakeDao: IntakeDao,
  private val transactionRunner: TransactionRunner,
  private val reminderScheduler: ReminderScheduler,
  private val clock: Clock,
  private val timeZoneProvider: TimeZoneProvider,
) {
  suspend fun saveEdit(
    medicationId: Long,
    details: MedicationDetailsUpdate,
    scheduleEdit: ScheduleEditData?,
  ): SaveMedicationEditResult = finishingWithoutCaller {
    val outcome = transactionRunner.runInTransaction {
      val existing = medicationDao.getById(medicationId)?.toDomain()
      if (existing == null || existing.isArchived) {
        return@runInTransaction null
      }
      val candidate = writeMedicationDetails(medicationDao, intakeDao, stockDao, existing, details)
      val previousUnit = existing.unit.takeIf { it != candidate.unit }
      val needsReschedule = if (existing.isAsNeeded) {
        require(scheduleEdit == null) { "As-needed medication cannot have a schedule" }
        false
      } else {
        updateActiveScheduleIfNeeded(
          medicationId = medicationId,
          scheduleEdit = requireNotNull(scheduleEdit) {
            "Scheduled medication requires schedule data"
          },
          previousUnit = previousUnit,
        )
      }
      candidate to needsReschedule
    } ?: return@finishingWithoutCaller SaveMedicationEditResult.Gone

    val (updatedMedication, needsReschedule) = outcome
    val reminderScheduled = if (needsReschedule) {
      reminderScheduler.tryReschedule()
    } else {
      shownReminders.tryRefresh()
      true
    }
    SaveMedicationEditResult.Saved(
      medication = updatedMedication,
      reminderScheduled = reminderScheduled,
    )
  }

  private suspend fun updateActiveScheduleIfNeeded(
    medicationId: Long,
    scheduleEdit: ScheduleEditData,
    previousUnit: String?,
  ): Boolean {
    val active = requireNotNull(scheduleDao.getActiveForMedication(medicationId)?.toDomain()) {
      "Active schedule for medication $medicationId not found"
    }
    val scheduleChanged = previousUnit != null ||
      scheduleEdit.times != active.times ||
      scheduleEdit.dayPattern != active.dayPattern ||
      scheduleEdit.startDate != active.startDate ||
      scheduleEdit.endDate != active.endDate
    if (!scheduleChanged) return false

    val now = clock.now()
    val today = now.toLocalDateTime(timeZoneProvider.current()).date
    val patternAnchorDate = validateAndAnchorScheduleEdit(
      existing = active,
      dayPattern = scheduleEdit.dayPattern,
      startDate = scheduleEdit.startDate,
      endDate = scheduleEdit.endDate,
      today = today,
    )
    scheduleVersioning.replaceActive(
      existing = active,
      previousUnit = previousUnit,
      times = scheduleEdit.times,
      dayPattern = scheduleEdit.dayPattern,
      startDate = scheduleEdit.startDate,
      endDate = scheduleEdit.endDate,
      patternAnchorDate = patternAnchorDate,
      now = now,
    )
    return true
  }
}

internal fun validateAndAnchorScheduleEdit(
  existing: Schedule,
  dayPattern: DayPattern,
  startDate: LocalDate,
  endDate: LocalDate?,
  today: LocalDate,
): LocalDate? {
  if (endDate != null) {
    require(endDate >= today) { "End date must not be before today" }
  }
  if (startDate != existing.startDate) {
    require(existing.startDate > today) {
      "Start date can only change while it is still to come"
    }
    require(startDate >= today) { "Start date must not be before today" }
  }
  return when {
    dayPattern != existing.dayPattern -> maxOf(startDate, today)
    startDate != existing.startDate -> null
    else -> existing.patternAnchorDate
  }
}
