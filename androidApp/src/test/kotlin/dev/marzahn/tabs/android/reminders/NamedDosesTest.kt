package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class NamedDosesTest {
  @Test
  fun eachDoseIsNamedAfterTheTimeWithItsStrengthAndAmount() {
    val doses = listOf(dose("Examplin", "10 mg", "1"), dose("Placebrin", strength = null, "0.5"))

    val named = TestReminderStrings.nameDoses("Due 08:00 \u00b7 snoozed", doses, fontScale = 1f)

    assertEquals(
      "Due 08:00 \u00b7 snoozed \u00b7 Examplin 10 mg, 1 tablet \u00b7 Placebrin, \u00bd tablet",
      named.collapsed,
    )
    assertEquals("Due 08:00 \u00b7 snoozed\nExamplin 10 mg, 1 tablet\nPlacebrin, \u00bd tablet", named.expanded)
  }

  @Test
  fun aTypedUnitReadsAsOnTheScreens() {
    val doses = listOf("Sprays" to "0.5", "spray" to "2", "Suppository" to "2", "scoop" to "2")
      .map { (unit, amount) -> dose("A", strength = null, amount, unit) }

    assertEquals(
      listOf("A, \u00bd spray", "A, 2 sprays", "A, 2 suppositories", "A, 2 scoop"),
      namesAt(fontScale = 1f, *doses.toTypedArray()),
    )
  }

  @Test
  fun aLongNameStrengthAndUnitAreCutAndTheAmountIsNot() {
    val long = dose(
      name = "Longnamed examplin hydrochloride",
      strength = "100 micrograms per actuation",
      amount = "123456789.125",
      unit = "level measuring spoonfuls",
    )

    assertEquals(
      listOf("Longnamed examplin hydrochlor\u2026 100 micrograms per\u2026, 123456789.125 level measuring spo\u2026"),
      namesAt(fontScale = 2f, long),
    )
  }

  @Test
  fun aCutNeverLeavesHalfAnEmoji() {
    val beforeTheEmoji = "x".repeat(28)
    val name = "$beforeTheEmoji\uD83D\uDC8Ax"

    assertEquals(
      listOf("$beforeTheEmoji\u2026, 1 tablet"),
      namesAt(fontScale = 1f, dose(name, strength = null, "1")),
    )
  }

  @Test
  fun dosesThatDoNotFitTheFontSizeAreCounted() {
    val ordinary = Array(6) { dose("Examplin", "10 mg", "1") }
    val name = "Examplin 10 mg, 1 tablet"

    assertEquals(List(4) { name } + "and 2 more", namesAt(fontScale = 1.15f, *ordinary))
    assertEquals(List(2) { name } + "and 4 more", namesAt(fontScale = 1.3f, *ordinary))
  }

  @Test
  fun atMostFiveDosesAreNamedHoweverShort() {
    val short = Array(7) { dose("A", strength = null, "1", unit = "ml") }

    assertEquals(List(5) { "A, 1 ml" } + "and 2 more", namesAt(fontScale = 1f, *short))
  }

  private fun namesAt(fontScale: Float, vararg doses: Dose): List<String> =
    TestReminderStrings.nameDoses("Due 08:00", doses.toList(), fontScale).expanded.lines().drop(1)

  private fun dose(name: String, strength: String?, amount: String, unit: String = "tablet") = Dose(
    medication = Medication(name = name, strength = strength, form = MedicationForm.Other, unit = unit),
    scheduleId = 1,
    scheduledAt = LocalDateTime(2026, 12, 15, 8, 0),
    fireAt = Instant.parse("2026-12-15T08:00:00Z"),
    amount = Amount.parse(amount),
    missedAt = Instant.parse("2026-12-16T00:00:00Z"),
  )
}
