package dev.marzahn.tabs.logic.stock

import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.test.LogicFixture
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.time.Instant

internal val monday = LocalDate(2026, 5, 4)
internal val mondaySeven = Instant.parse("2026-05-04T07:00:00Z")
internal val eightOClock = LocalTime(8, 0)

internal data class Low(val daysLeft: Int?, val level: StockLevel)

internal fun LogicFixture.observeLow(): Flow<List<Low>> =
  lowStocks.observe().map { all -> all.map { Low(it.reason.daysLeft, it.reason.level) } }

internal suspend fun LogicFixture.addScheduled(
  times: List<LocalTime> = listOf(eightOClock),
  dayPattern: DayPattern = DayPattern.Daily,
  startDate: LocalDate = monday,
  endDate: LocalDate? = null,
): ScheduledMedication {
  val saved = schedules.addMedicationWithSchedule(
    medication = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"),
    times = times.map { ScheduleTime(it, amount("1")) },
    dayPattern = dayPattern,
    startDate = startDate,
    endDate = endDate,
  )
  return ScheduledMedication(saved.medication.id, saved.schedule.id)
}

internal suspend fun LogicFixture.halveTheDose(medication: ScheduledMedication) {
  val active = checkNotNull(schedules.getActiveForMedication(medication.medicationId))
  schedules.edit(active.id, listOf(ScheduleTime(eightOClock, amount("0.5"))), active.dayPattern, active.startDate)
}

internal suspend fun LogicFixture.takeMondaysDose(medication: ScheduledMedication) =
  intakes.recordTakenForDose(
    dose = DoseRef(medication.scheduleId, LocalDateTime(monday, eightOClock)),
    medicationId = medication.medicationId,
    amount = amount("1"),
    takenAt = clock.current,
    recordedAt = clock.current,
  )

internal suspend fun LogicFixture.warnUnder(count: String, medicationId: Long) =
  stocks.setLowStockSettings(medicationId, LowStockSettings(warningCount = amount(count)))
