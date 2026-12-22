package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.test.LogicFixture
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

internal data class ScheduledMedication(val medicationId: Long, val scheduleId: Long)

internal fun amount(text: String): Amount = Amount.parse(text)

internal fun quantity(text: String): StockQuantity = StockQuantity.parse(text)

internal fun left(text: String): StockLevel.Left = StockLevel.Left(quantity(text))

internal suspend fun LogicFixture.addExamplin(): ScheduledMedication {
  val saved = schedules.addMedicationWithSchedule(
    medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
    times = listOf(ScheduleTime(LocalTime(8, 0), amount("1"))),
    dayPattern = DayPattern.Daily,
    startDate = LocalDate(2026, 5, 1),
  )
  return ScheduledMedication(saved.medication.id, saved.schedule.id)
}

internal suspend fun LogicFixture.takeNow(medication: ScheduledMedication, text: String): Intake.Taken =
  unscheduled.record(
    medication.medicationId,
    UnscheduledIntakeEntry(amount(text), clock.current, clock.current, TimeZone.UTC),
  )

internal suspend fun LogicFixture.stockOf(medication: ScheduledMedication): Stock? =
  stocks.observe(medication.medicationId).first()
