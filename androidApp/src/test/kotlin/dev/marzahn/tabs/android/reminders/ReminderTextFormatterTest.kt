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
import kotlin.test.assertNull
import kotlin.time.Instant

class ReminderTextFormatterTest {
  private val formatter = ReminderTextFormatter(
    strings = TestReminderStrings,
    timeFormatter = ReminderTimeFormatter { time ->
      "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
    },
  )

  private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
  private val fireAt = Instant.parse("2026-12-15T08:00:00Z")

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
  fun formatsSingleDoseAndHidesMedicationOnLockScreen() {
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
        ),
      ),
    )

    val content = formatter.format(group, snoozed = false)

    assertEquals("Examplin 10 mg is due", content.title)
    assertEquals("1 tablet \u00b7 08:00", content.collapsedText)
    assertEquals(emptyList(), content.expandedLines)
    assertNull(content.subText)
    assertEquals("1 medication due", content.publicTitle)
    assertEquals("Due 08:00", content.publicText)
    assertFalse(content.publicTitle.contains("Examplin"))
    assertFalse(content.publicText.contains("Examplin"))
    assertEquals("Take", content.takeActionLabel)
    assertEquals("Snooze", content.snoozeActionLabel)
    assertEquals("Skip", content.skipActionLabel)
  }

  @Test
  fun formatsMultipleDosesWithInboxLinesAndLockScreenPrivacy() {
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
        ),
        Dose(
          medication = sampline,
          scheduleId = 2,
          scheduledAt = dueAt,
          fireAt = fireAt,
          amount = Amount.parse("2.5"),
        ),
      ),
    )

    val content = formatter.format(group, snoozed = false)

    assertEquals("2 medications due", content.title)
    assertEquals("Examplin 10 mg, Sampline 5 mg/5 ml", content.collapsedText)
    assertEquals(
      listOf(
        "Examplin 10 mg \u00b7 1 tablet",
        "Sampline 5 mg/5 ml \u00b7 2.5 ml",
      ),
      content.expandedLines,
    )
    assertEquals("Due 08:00", content.subText)
    assertEquals("2 medications due", content.publicTitle)
    assertEquals("Due 08:00", content.publicText)
    assertFalse(content.publicTitle.contains("Examplin"))
    assertFalse(content.publicText.contains("Sampline"))
    assertEquals("Take all", content.takeActionLabel)
    assertEquals("Snooze", content.snoozeActionLabel)
    assertEquals("Skip all", content.skipActionLabel)
  }

  @Test
  fun formatsSnoozedSubtextForSingleAndMultipleDoses() {
    val singleGroup = ReminderGroup(
      dueAt = dueAt,
      fireAt = fireAt,
      doses = listOf(
        Dose(
          medication = examplin.copy(strength = null),
          scheduleId = 1,
          scheduledAt = dueAt,
          fireAt = fireAt,
          amount = Amount.parse("0.5"),
        ),
      ),
    )

    val content = formatter.format(singleGroup, snoozed = true)

    assertEquals("Examplin is due", content.title)
    assertEquals("\u00bd tablet \u00b7 08:00", content.collapsedText)
    assertEquals("Due 08:00 \u00b7 snoozed", content.subText)
    assertEquals("Due 08:00 \u00b7 snoozed", content.publicText)
  }

  private object TestReminderStrings : ReminderStrings {
    override fun medicationsDue(count: Int): String =
      if (count == 1) "1 medication due" else "$count medications due"

    override fun oneDoseTitle(medicationLabel: String): String = "$medicationLabel is due"

    override fun oneDoseText(amountText: String, formattedTime: String): String =
      "$amountText \u00b7 $formattedTime"

    override fun doseLine(medicationLabel: String, amountText: String): String =
      "$medicationLabel \u00b7 $amountText"

    override fun dueTime(formattedTime: String): String = "Due $formattedTime"

    override fun dueTimeSnoozed(formattedTime: String): String = "Due $formattedTime \u00b7 snoozed"

    override val actionTakeAll: String = "Take all"
    override val actionTake: String = "Take"
    override val actionSnooze: String = "Snooze"
    override val actionSkipAll: String = "Skip all"
    override val actionSkip: String = "Skip"
  }
}
