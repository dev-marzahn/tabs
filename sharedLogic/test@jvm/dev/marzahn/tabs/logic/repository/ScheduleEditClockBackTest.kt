package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.database.toTimeEntities
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseState
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.addExamplin
import dev.marzahn.tabs.logic.test.addExamplinEditedOnThe20th
import dev.marzahn.tabs.logic.test.at
import dev.marzahn.tabs.logic.test.editToHours
import dev.marzahn.tabs.logic.test.march
import dev.marzahn.tabs.logic.test.plannedHoursOn
import dev.marzahn.tabs.logic.test.takeDoseDueAt
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ScheduleEditClockBackTest {
  @Test
  fun editBeforeTheActiveVersionStartsKeepsEveryRecordReadable() = withLogicFixture(now = march(20, 7)) {
    val medication = addExamplin()
    val original = schedules.add(medication.id, listOf(at(8)), DayPattern.Daily, startDate = march(1))
    clock.current = march(20, 8, 5)
    val taken = takeDoseDueAt(march(20, 8))

    clock.current = march(18, 7)
    val edited = editToHours(original, 9)

    assertEquals(listOf(medication), medications.getAll())
    assertEquals(
      listOf(MedicationWithActiveSchedule(medication, edited)),
      medications.medicationsWithActiveSchedules.first(),
    )
    assertEquals(listOf(original.id, edited.id), schedules.getAll().map { it.id })
    assertEquals(listOf<Intake>(taken), intakes.getAll())

    clock.current = march(20, 8, 10)
    val recorded = history.dayLog(march(20)).doses.first()
    assertEquals(DoseState.Taken(taken), recorded.stateAt(clock.current))
    assertEquals(Amount.parse("1"), recorded.dose.amount)
  }

  @Test
  fun unitChangeBeforeTheActiveVersionStartsKeepsTheReenteredScheduleReadable() =
    withLogicFixture(now = march(20, 7)) {
      val medication = addExamplin()
      schedules.add(medication.id, listOf(at(8)), DayPattern.Daily, startDate = march(1))

      clock.current = march(18, 7)
      val inCapsules = listOf(at(8, amount = "2"))
      val saved = editor.saveEdit(
        medicationId = medication.id,
        details = MedicationDetailsUpdate(name = "Examplin", form = MedicationForm.Capsule, unit = "capsule"),
        scheduleEdit = ScheduleEditData(inCapsules, DayPattern.Daily, startDate = march(1), endDate = null),
      )

      val updated = assertIs<SaveMedicationEditResult.Saved>(saved).medication
      val active = medications.medicationsWithActiveSchedules.first().single()
      assertEquals(updated, active.medication)
      assertEquals(inCapsules, active.schedule?.times)
      val next = doses.nextReminder()?.doses?.single()
      assertEquals(march(18, 8), next?.fireAt)
      assertEquals(Amount.parse("2"), next?.amount)
      assertEquals("capsule", next?.medication?.unit)
    }

  @Test
  fun editBeforeTheActiveVersionStartsReplacesEveryLaterDoseOfEarlierVersions() =
    withLogicFixture(now = march(1, 6)) {
      val medication = addExamplin()
      val first = schedules.add(medication.id, listOf(at(8), at(20)), DayPattern.Daily, startDate = march(1))
      clock.current = march(20, 10)
      val second = editToHours(first, 8, 21)

      clock.current = march(18, 10)
      editToHours(second, 8, 18)

      assertEquals(march(18, 18), doses.nextReminder()?.fireAt)
      assertEquals(listOf(8, 20), plannedHoursOn(march(17)))
      for (day in 18..21) {
        assertEquals(listOf(8, 18), plannedHoursOn(march(day)), "March $day")
      }
    }

  @Test
  fun editBeforeAnEarlierArchiveGivesEveryDoseUpToAndPastThatArchive() = withLogicFixture(now = march(1, 6)) {
    val medication = addExamplin()
    schedules.add(medication.id, listOf(at(8)), DayPattern.Daily, startDate = march(1))
    clock.current = march(15, 10)
    medications.archive(medication.id)
    clock.current = march(16, 10)
    val restored = assertIs<RestoreMedicationResult.Scheduled>(medications.restore(medication.id)).schedule

    clock.current = march(12, 10)
    editToHours(restored, 9)

    assertEquals(listOf(8), plannedHoursOn(march(12)))
    for (day in 13..17) {
      assertEquals(listOf(9), plannedHoursOn(march(day)), "March $day")
      assertEquals(1, doses.dueAt(march(day, 9)).size, "March $day")
    }
  }

  @Test
  fun restoreBeforeTheArchiveInstantBringsBackNoDroppedDose() = withLogicFixture(now = march(1, 6)) {
    val medication = addExamplin()
    schedules.add(medication.id, listOf(at(8), at(20)), DayPattern.Daily, startDate = march(1))
    clock.current = march(15, 10)
    medications.archive(medication.id)

    clock.current = march(15, 9, 58)
    medications.restore(medication.id)

    assertEquals(listOf(20), plannedHoursOn(march(15)))
  }

  @Test
  fun editBeforeAnArchiveSinceRestoredBringsBackNoDroppedDose() = withLogicFixture(now = march(1, 6)) {
    val medication = addExamplin()
    schedules.add(medication.id, listOf(at(8), at(20)), DayPattern.Daily, startDate = march(1))
    clock.current = march(15, 10)
    medications.archive(medication.id)
    clock.current = march(15, 10, 10)
    val restored = assertIs<RestoreMedicationResult.Scheduled>(medications.restore(medication.id)).schedule

    clock.current = march(15, 9, 50)
    editToHours(restored, 8, 21)

    assertEquals(listOf(21), plannedHoursOn(march(15)))
  }

  @Test
  fun everyNDaysKeepsItsDaysWhenEditedBeforeTheDayItsPatternCountsFrom() = withLogicFixture(now = march(1, 6)) {
    val medication = addExamplin()
    val daily = schedules.add(medication.id, listOf(at(8)), DayPattern.Daily, startDate = march(1))
    clock.current = march(20, 7)
    val everyThreeDays = schedules.edit(daily.id, daily.times, DayPattern.EveryNDays(3), startDate = march(1))

    clock.current = march(13, 7)
    editToHours(everyThreeDays, 9)

    assertEquals(march(14, 9), doses.nextReminder()?.fireAt)
    assertEquals(
      listOf(14, 17, 20, 23),
      (13..23).filter { day -> plannedHoursOn(march(day)).isNotEmpty() },
    )
  }

  @Test
  fun storedVersionEndingBeforeItStartsIsReadWithoutChangingAnyRow() = withLogicFixture(now = march(1, 6)) {
    val medication = addExamplin()
    val first = schedules.add(medication.id, listOf(at(8)), DayPattern.Daily, startDate = march(1))
    clock.current = march(19, 7)
    val second = editToHours(first, 8, 20)
    clock.current = march(19, 8, 5)
    val taken = takeDoseDueAt(march(19, 8))
    storeEditEndingTheVersionBeforeItStarts(second, editedAt = march(17, 10))
    val storedRows = scheduleDao.getAll()

    clock.current = march(17, 10)
    assertEquals(listOf(medication), medications.getAll())
    assertEquals(3, schedules.getAll().size)
    assertEquals(listOf(at(9)), medications.medicationsWithActiveSchedules.first().single().schedule?.times)
    assertEquals(listOf<Intake>(taken), intakes.getAll())
    assertEquals(march(18, 9), doses.nextReminder()?.fireAt)
    assertEquals(listOf(9), plannedHoursOn(march(18)))
    assertEquals(listOf(8, 9), plannedHoursOn(march(19)))
    assertEquals(listOf(9), plannedHoursOn(march(20)))

    assertEquals(storedRows, scheduleDao.getAll())
  }

  @Test
  fun everyDoseTodayShowsAsComingHasItsReminderUpToAndPastTheEdit() = withLogicFixture(now = march(10, 7)) {
    addExamplinEditedOnThe20th()

    clock.current = march(18, 12)

    val coming = (18..22).flatMap { day -> doses.forDate(march(day)) }
      .filter { it.stateAt(clock.current) == DoseState.Upcoming }
      .map { it.dose }
    assertEquals(coming, remindersBefore(march(23)).flatMap { it.doses })
    assertEquals(
      listOf(
        march(18, 20),
        march(19, 8),
        march(19, 20),
        march(20, 8),
        march(20, 21),
        march(21, 8),
        march(21, 21),
        march(22, 8),
        march(22, 21),
      ),
      coming.map { it.fireAt },
    )
  }

  @Test
  fun nextDoseNamedAfterASaveAndUnderNextIsTheOneTheNextReminderIsFor() = withLogicFixture(now = march(10, 7)) {
    val medication = addExamplinEditedOnThe20th()

    clock.current = march(18, 12)
    assertEquals(march(18, 20), doses.nextDoseFor(medication.id)?.fireAt)
    assertEquals(doses.nextReminder()?.doses?.single(), doses.nextDoseFor(medication.id))

    clock.current = march(18, 20, 30)
    assertEquals(march(19, 8), doses.nextDoseFor(medication.id)?.fireAt)
    assertEquals(doses.nextReminder()?.doses, doses.nextDosePerMedicationAfter(march(18)))
  }
}

private suspend fun LogicFixture.remindersBefore(date: LocalDate): List<ReminderGroup> = buildList {
  var next = doses.nextReminder()
  while (next != null && next.dueAt.date < date) {
    add(next)
    next = doses.nextReminder(from = next.fireAt + 1.minutes)
  }
}

private suspend fun LogicFixture.storeEditEndingTheVersionBeforeItStarts(version: Schedule, editedAt: Instant) {
  val edited = version.copy(id = 0, times = listOf(at(9)), effectiveFrom = editedAt)
  scheduleDao.replaceSchedule(
    oldScheduleId = version.id,
    effectiveUntilEpochMillis = editedAt.toEpochMilliseconds(),
    newSchedule = edited.toEntity(),
    newTimes = edited.toTimeEntities(scheduleId = 0),
  )
}
