package dev.marzahn.tabs.logic.doses

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleClosed
import kotlin.time.Instant

internal data class ScheduleVersion(
  val medication: Medication,
  val schedule: Schedule,
  val endsAt: Instant?,
  val dropsUnansweredAt: List<Instant>,
) {
  val hasReminders: Boolean
    get() = !medication.isArchived && !medication.isAsNeeded

  fun showsUnansweredDose(fireAt: Instant, missedAt: Instant): Boolean =
    fireAt >= schedule.effectiveFrom &&
      (endsAt == null || fireAt < endsAt) &&
      dropsUnansweredAt.none { fireAt <= it && it < missedAt }
}

internal fun scheduleVersionsOf(
  medication: Medication,
  schedules: List<Schedule>,
  now: Instant,
): List<ScheduleVersion> {
  val inSavedOrder = schedules.sortedBy { it.id }
  val archivedNoLaterThanNow = medication.archivedAt?.let { minOf(it, now) }
  return inSavedOrder.mapIndexed { index, schedule ->
    val savedSince = inSavedOrder.drop(index)
    val archivedAt = savedSince.archiveInstants() + listOfNotNull(archivedNoLaterThanNow)
    val replacedAt = savedSince.drop(1).map { it.effectiveFrom }
    ScheduleVersion(
      medication = medication,
      schedule = schedule,
      endsAt = schedule.closed?.let { closed -> (replacedAt + archivedAt + closed.at).min() },
      dropsUnansweredAt = archivedAt + savedSince.restoreInstants(),
    )
  }
}

private fun List<Schedule>.archiveInstants(): List<Instant> =
  mapNotNull { it.closed }.filterIsInstance<ScheduleClosed.ByArchive>().map { it.at }

private fun List<Schedule>.restoreInstants(): List<Instant> =
  zipWithNext()
    .filter { (previous, _) -> previous.closed is ScheduleClosed.ByArchive }
    .map { (_, restored) -> restored.effectiveFrom }
