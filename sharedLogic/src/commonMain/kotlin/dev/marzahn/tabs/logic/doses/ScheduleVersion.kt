package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleClosed
import kotlin.time.Instant

internal data class ScheduleVersion(
  val medication: Medication,
  val schedule: Schedule,
  val endsAt: Instant?,
  val archivedAt: List<Instant>,
) {
  val isScheduledAndActive: Boolean
    get() = !medication.isArchived && !medication.isAsNeeded && schedule.isActive

  fun showsUnansweredDose(fireAt: Instant, missedAt: Instant): Boolean =
    fireAt >= schedule.effectiveFrom &&
      (endsAt == null || fireAt < endsAt) &&
      archivedAt.none { fireAt <= it && it < missedAt }
}

internal fun scheduleVersionsOf(medication: Medication, schedules: List<Schedule>): List<ScheduleVersion> {
  val inSavedOrder = schedules.sortedBy { it.id }
  return inSavedOrder.mapIndexed { index, schedule ->
    val savedLater = inSavedOrder.drop(index + 1)
    ScheduleVersion(
      medication = medication,
      schedule = schedule,
      endsAt = schedule.closed?.let { closed -> (savedLater.map { it.effectiveFrom } + closed.at).min() },
      archivedAt = listOfNotNull(medication.archivedAt) + (savedLater + schedule).archiveInstants(),
    )
  }
}

private fun List<Schedule>.archiveInstants(): List<Instant> =
  mapNotNull { it.closed }.filterIsInstance<ScheduleClosed.ByArchive>().map { it.at }
