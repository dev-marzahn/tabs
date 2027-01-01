package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.addExamplin
import dev.marzahn.tabs.logic.test.addExamplinEditedOnThe20th
import dev.marzahn.tabs.logic.test.at
import dev.marzahn.tabs.logic.test.march
import dev.marzahn.tabs.logic.test.plannedHoursOn
import dev.marzahn.tabs.logic.test.takeDoseDueAt
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ArchiveClockBackTest {
  @Test
  fun restoreAtOnceBeforeTheActiveVersionStartsLeavesOnlyTimesAfterTheRestore() =
    withLogicFixture(now = march(10, 7)) {
      val medication = addExamplinEditedOnThe20th()

      clock.current = march(18, 12)
      medications.archive(medication.id)
      medications.restore(medication.id)

      assertEquals(listOf(8, 20), plannedHoursOn(march(17)))
      assertEquals(listOf(21), plannedHoursOn(march(18)))
      assertEquals(march(18, 21), doses.nextReminder()?.fireAt)
    }

  @Test
  fun restoreDaysAfterAnArchiveBeforeTheActiveVersionStartsLeavesTheArchivedDaysEmpty() =
    withLogicFixture(now = march(10, 7)) {
      val medication = addExamplinEditedOnThe20th()

      clock.current = march(18, 12)
      medications.archive(medication.id)
      clock.current = march(21, 12)
      medications.restore(medication.id)

      assertEquals(listOf(8, 20), plannedHoursOn(march(17)))
      assertNothingPlannedOn(18..20)
      assertEquals(listOf(21), plannedHoursOn(march(21)))
    }

  @Test
  fun restoreDaysBeforeTheArchiveInstantBringsBackNoDoseFromBeforeTheRestore() =
    withLogicFixture(now = march(1, 6)) {
      val medication = addExamplinArchivedOnThe15th()

      clock.current = march(12, 10)
      medications.restore(medication.id)

      assertEquals(listOf(8, 20), plannedHoursOn(march(11)))
      assertEquals(listOf(20), plannedHoursOn(march(12)))
      for (day in 13..16) {
        assertEquals(listOf(8, 20), plannedHoursOn(march(day)), "March $day")
      }
    }

  @Test
  fun archivedBeforeTheActiveVersionStartsHasNoDoseToComeAndNoReminder() = withLogicFixture(now = march(10, 7)) {
    val medication = addExamplinEditedOnThe20th()

    clock.current = march(18, 12)
    medications.archive(medication.id)

    assertNothingPlannedOn(18..22)
    assertNull(doses.nextReminder())
  }

  @Test
  fun clockBackBeforeTheArchiveInstantGivesAnArchivedMedicationNoDoseToCome() =
    withLogicFixture(now = march(1, 6)) {
      addExamplinArchivedOnThe15th()

      clock.current = march(12, 10)

      assertNothingPlannedOn(12..16)
      assertNull(doses.nextReminder())
    }

  @Test
  fun archiveAndRestoreBeforeTheActiveVersionStartsKeepsEveryIntake() = withLogicFixture(now = march(10, 7)) {
    val medication = addExamplinEditedOnThe20th()
    clock.current = march(20, 21, 5)
    val takenAfterTheEdit = takeDoseDueAt(march(20, 21))
    clock.current = march(18, 12)
    val takenWithTheClockBack = takeDoseDueAt(march(18, 8))

    medications.archive(medication.id)
    clock.current = march(21, 12)
    medications.restore(medication.id)
    val storedRows = scheduleDao.getAll()

    assertEquals(listOf<Intake>(takenAfterTheEdit, takenWithTheClockBack), intakes.getAll())
    assertEquals(listOf<Intake?>(takenWithTheClockBack), history.dayLog(march(18)).doses.map { it.intake })
    assertEquals(listOf<Intake?>(takenAfterTheEdit), history.dayLog(march(20)).doses.map { it.intake })
    assertEquals(storedRows, scheduleDao.getAll())
  }

  @Test
  fun archiveStoredAsTheActiveVersionsStartIsReadAndRestoredWithoutChangingItsRow() =
    withLogicFixture(now = march(10, 7)) {
      val medication = addExamplinEditedOnThe20th()
      clock.current = march(18, 12)
      storeArchiveAtTheActiveVersionsStart(medication)
      val storedRows = scheduleDao.getAll()

      assertNothingPlannedOn(18..22)
      medications.restore(medication.id)

      assertEquals(listOf(21), plannedHoursOn(march(18)))
      assertEquals(storedRows, scheduleDao.getAll().dropLast(1))
    }
}

private suspend fun LogicFixture.addExamplinArchivedOnThe15th(): Medication {
  val medication = addExamplin()
  schedules.add(medication.id, listOf(at(8), at(20)), DayPattern.Daily, startDate = march(1))
  clock.current = march(15, 10)
  medications.archive(medication.id)
  return medication
}

private suspend fun LogicFixture.storeArchiveAtTheActiveVersionsStart(medication: Medication) {
  val active = requireNotNull(schedules.getActiveForMedication(medication.id))
  scheduleDao.closeActiveForArchive(medication.id, active.effectiveFrom.toEpochMilliseconds())
  medications.archive(medication.id)
}

private suspend fun LogicFixture.assertNothingPlannedOn(days: IntRange) {
  for (day in days) {
    assertEquals(emptyList(), plannedHoursOn(march(day)), "March $day")
  }
}
