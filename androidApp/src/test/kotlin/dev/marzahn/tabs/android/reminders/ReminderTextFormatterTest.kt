package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant

class ReminderTextFormatterTest {
  private val formatter = ReminderTextFormatter(strings = TestReminderStrings)

  private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
  private val fireAt = Instant.parse("2026-12-15T08:00:00Z")
  private val missedAt = Instant.parse("2026-12-16T00:00:00Z")

  private val examplin = Medication(
    id = 1,
    name = "Examplin",
    strength = "10 mg",
    form = MedicationForm.Tablet,
    unit = "tablet",
  )

  private val sampline = Medication(
    id = 2,
    name = "Sampline",
    strength = "5 mg/5 ml",
    form = MedicationForm.Liquid,
    unit = "ml",
  )

  @Test
  fun formatsSingleDoseWithoutNamingMedication() {
    val group = singleDoseGroupAt(LocalTime(8, 0))

    val content = formatter.format(group, snoozed = false, is24Hour = true)

    assertEquals("1 medication due", content.publicTitle)
    assertEquals("Due 08:00", content.publicText)
    assertFalse(content.publicTitle.contains("Examplin"))
    assertFalse(content.publicText.contains("Examplin"))
    assertEquals("Take", content.takeActionLabel)
    assertEquals("Snooze", content.snoozeActionLabel)
    assertEquals("Skip", content.skipActionLabel)
  }

  @Test
  fun formatsMultipleDosesWithoutNamingMedications() {
    val group = ReminderGroup(
      dueAt = dueAt,
      fireAt = fireAt,
      doses = listOf(
        Dose(
          medication = examplin,
          scheduleId = 1,
          scheduledAt = dueAt,
          fireAt = fireAt,
          amount = Amount.parse("1"),
          missedAt = missedAt,
        ),
        Dose(
          medication = sampline,
          scheduleId = 2,
          scheduledAt = dueAt,
          fireAt = fireAt,
          amount = Amount.parse("2.5"),
          missedAt = missedAt,
        ),
      ),
    )

    val content = formatter.format(group, snoozed = false, is24Hour = true)

    assertEquals("2 medications due", content.publicTitle)
    assertEquals("Due 08:00", content.publicText)
    assertFalse(content.publicTitle.contains("Examplin"))
    assertFalse(content.publicText.contains("Sampline"))
    assertEquals("Take all", content.takeActionLabel)
    assertEquals("Snooze", content.snoozeActionLabel)
    assertEquals("Skip all", content.skipActionLabel)
  }

  @Test
  fun formatsSnoozedDueTextWithoutNamingMedication() {
    val singleGroup = singleDoseGroupAt(
      time = LocalTime(8, 0),
      medication = examplin.copy(strength = null),
      amount = Amount.parse("0.5"),
    )

    val content = formatter.format(singleGroup, snoozed = true, is24Hour = true)

    assertEquals("1 medication due", content.publicTitle)
    assertEquals("Due 08:00 \u00b7 snoozed", content.publicText)
    assertFalse(content.publicTitle.contains("Examplin"))
    assertFalse(content.publicText.contains("Examplin"))
  }

  @Test
  fun formatsDueTimesAsScreensSetsIn12And24HourModes() {
    val cases = listOf(
      DueTimeCase(LocalTime(0, 15), is24Hour = false, snoozed = false, expected = "Due 12:15\u00A0am"),
      DueTimeCase(LocalTime(8, 0), is24Hour = false, snoozed = false, expected = "Due 8:00\u00A0am"),
      DueTimeCase(LocalTime(12, 0), is24Hour = false, snoozed = false, expected = "Due 12:00\u00A0pm"),
      DueTimeCase(LocalTime(18, 30), is24Hour = false, snoozed = false, expected = "Due 6:30\u00A0pm"),
      DueTimeCase(
        LocalTime(18, 0),
        is24Hour = false,
        snoozed = true,
        expected = "Due 6:00\u00A0pm \u00b7 snoozed",
      ),
      DueTimeCase(LocalTime(0, 15), is24Hour = true, snoozed = false, expected = "Due 00:15"),
      DueTimeCase(LocalTime(8, 0), is24Hour = true, snoozed = false, expected = "Due 08:00"),
      DueTimeCase(LocalTime(18, 30), is24Hour = true, snoozed = false, expected = "Due 18:30"),
      DueTimeCase(
        LocalTime(18, 30),
        is24Hour = true,
        snoozed = true,
        expected = "Due 18:30 \u00b7 snoozed",
      ),
    )

    for (case in cases) {
      val content = formatter.format(
        group = singleDoseGroupAt(case.time),
        snoozed = case.snoozed,
        is24Hour = case.is24Hour,
      )
      assertEquals(case.expected, content.publicText)
    }
  }

  private fun singleDoseGroupAt(
    time: LocalTime,
    medication: Medication = examplin,
    amount: Amount = Amount.parse("1"),
  ): ReminderGroup {
    val scheduledAt = LocalDateTime(2026, 12, 15, time.hour, time.minute)
    return ReminderGroup(
      dueAt = scheduledAt,
      fireAt = fireAt,
      doses = listOf(
        Dose(
          medication = medication,
          scheduleId = 1,
          scheduledAt = scheduledAt,
          fireAt = fireAt,
          amount = amount,
          missedAt = missedAt,
        ),
      ),
    )
  }

  private data class DueTimeCase(
    val time: LocalTime,
    val is24Hour: Boolean,
    val snoozed: Boolean,
    val expected: String,
  )

  private object TestReminderStrings : ReminderStrings {
    override fun medicationsDue(count: Int): String =
      if (count == 1) "1 medication due" else "$count medications due"

    override fun dueTime(formattedTime: String): String = "Due $formattedTime"

    override fun dueTimeSnoozed(formattedTime: String): String = "Due $formattedTime \u00b7 snoozed"

    override val actionTakeAll: String = "Take all"
    override val actionTake: String = "Take"
    override val actionSnooze: String = "Snooze"
    override val actionSkipAll: String = "Skip all"
    override val actionSkip: String = "Skip"
  }
}
