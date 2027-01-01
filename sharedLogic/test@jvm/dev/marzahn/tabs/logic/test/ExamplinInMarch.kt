package dev.marzahn.tabs.logic.test

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Instant

internal suspend fun LogicFixture.addExamplin(): Medication =
  medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))

internal suspend fun LogicFixture.addExamplinEditedOnThe20th(): Medication {
  val medication = addExamplin()
  val original = schedules.add(medication.id, listOf(at(8), at(20)), DayPattern.Daily, startDate = march(10))
  clock.current = march(20, 12)
  editToHours(original, 8, 21)
  return medication
}

internal suspend fun LogicFixture.editToHours(schedule: Schedule, vararg hours: Int): Schedule =
  schedules.edit(schedule.id, hours.map { at(it) }, schedule.dayPattern, schedule.startDate)

internal suspend fun LogicFixture.takeDoseDueAt(fireAt: Instant): Intake.Taken {
  val dose = doses.dueAt(fireAt).single()
  return intakes.recordTakenForDose(dose.ref, dose.medication.id, dose.amount, clock.current, clock.current)
}

internal suspend fun LogicFixture.plannedHoursOn(date: LocalDate): List<Int> =
  doses.forDate(date).map { it.dose.scheduledAt.hour }

internal fun at(hour: Int, amount: String = "1") = ScheduleTime(LocalTime(hour, 0), Amount.parse(amount))

internal fun march(day: Int) = LocalDate(2026, 3, day)

internal fun march(day: Int, hour: Int, minute: Int = 0): Instant =
  LocalDateTime(march(day), LocalTime(hour, minute)).toInstant(TimeZone.UTC)
