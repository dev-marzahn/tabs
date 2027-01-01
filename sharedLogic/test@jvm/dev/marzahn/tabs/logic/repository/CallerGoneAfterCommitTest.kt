package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.addExamplin
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.at
import dev.marzahn.tabs.logic.test.takeDoseDueAt
import dev.marzahn.tabs.logic.test.withLogicFixture
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class CallerGoneAfterCommitTest {
  private val eightAm = Instant.parse("2026-05-01T08:00:00Z")
  private val inTablets = MedicationDetailsUpdate("Examplin", form = MedicationForm.Tablet, unit = "tablet")

  @Test
  fun everyCommittedChangeStillSetsTheReminders() = withLogicFixture(now = eightAm) {
    assertRemindersSetAfterCallerLeft("add a medication with its schedule") { addExamplin() }
    val examplin = medications.getAll().single().id

    assertRemindersSetAfterCallerLeft("answer a dose") { takeDoseDueAt(eightAm) }
    val answeredDose = checkNotNull(intakes.getAll().single().dose)
    assertRemindersSetAfterCallerLeft("clear an answer") { intakes.clearForDose(answeredDose) }

    assertRemindersSetAfterCallerLeft("change the unit") {
      val newAmounts = listOf(at(8)).associate { it.time to it.amount }
      medications.updateDetails(examplin, inTablets.copy(unit = "capsule", replacementAmountsByTime = newAmounts))
    }
    assertRemindersSetAfterCallerLeft("edit a medication and its schedule") {
      editor.saveEdit(
        examplin,
        inTablets,
        ScheduleEditData(listOf(at(9)), DayPattern.Daily, startDate = LocalDate(2026, 5, 1), endDate = null),
      )
    }

    assertRemindersSetAfterCallerLeft("archive") { medications.archive(examplin) }
    assertRemindersSetAfterCallerLeft("restore") { medications.restore(examplin) }
    assertRemindersSetAfterCallerLeft("delete") { medications.delete(examplin) }
  }

  private suspend fun LogicFixture.assertRemindersSetAfterCallerLeft(
    change: String,
    make: suspend LogicFixture.() -> Unit,
  ) = coroutineScope {
    val before = scheduler.rescheduleCount
    val caller = launch { make() }
    onCommitted = { caller.cancel() }
    caller.join()
    onCommitted = {}
    assertEquals(before + 1, scheduler.rescheduleCount, change)
  }
}
