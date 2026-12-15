package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.content.Context
import android.text.format.DateFormat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class AndroidReminderNotifierInstrumentedTest {
  @Test
  fun multiDoseNotificationNeverNamesMedicationsAndKeepsIntentsAndActions() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notifier = AndroidReminderNotifier(
      context,
      ReminderTextFormatter(AndroidReminderStrings(context)),
    )
    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    val group = ReminderGroup(
      dueAt = dueAt,
      fireAt = Instant.parse("2026-12-15T08:00:00Z"),
      doses = listOf(
        sampleDose(id = 1L, name = "Examplin", strength = "10 mg", dueAt = dueAt),
        sampleDose(id = 2L, name = "Sampline", strength = "5 mg", dueAt = dueAt),
      ),
    )

    val notification = notifier.buildNotification(group, snoozed = false, alert = true)

    assertNotNull(notification.contentIntent)
    assertNotNull(notification.deleteIntent)
    assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)

    val actions = notification.actions.orEmpty()
    assertEquals(listOf("Take all", "Snooze", "Skip all"), actions.map { it.title.toString() })
    assertTrue(actions.all { it.actionIntent != null })

    val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    val subText = notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
    val textLines = notification.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
      ?.joinToString("\n")
      .orEmpty()
    assertEquals("2 medications due", title)
    assertEquals(expectedEightAmDueText(context), text)
    for (field in listOf(title, text, subText, textLines)) {
      assertFalse(field.contains("Examplin"))
      assertFalse(field.contains("Sampline"))
      assertFalse(field.contains("10 mg"))
      assertFalse(field.contains("5 mg"))
    }

    try {
      notifier.show(group, snoozed = false, alert = true)
    } finally {
      notifier.cancel(dueAt)
    }
  }

  @Test
  fun singleDoseNotificationNeverNamesMedicationAndKeepsActions() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notifier = AndroidReminderNotifier(
      context,
      ReminderTextFormatter(AndroidReminderStrings(context)),
    )
    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    val singleGroup = ReminderGroup(
      dueAt = dueAt,
      fireAt = Instant.parse("2026-12-15T08:00:00Z"),
      doses = listOf(
        sampleDose(id = 1L, name = "Examplin", strength = "10 mg", dueAt = dueAt),
      ),
    )

    val notification = notifier.buildNotification(
      group = singleGroup,
      snoozed = false,
      alert = true,
    )

    assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
    val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    assertEquals("1 medication due", title)
    assertEquals(expectedEightAmDueText(context), text)
    assertFalse(title.contains("Examplin"))
    assertFalse(text.contains("Examplin"))
    assertFalse(title.contains("10 mg"))
    assertFalse(text.contains("10 mg"))
    assertEquals(
      listOf("Take", "Snooze", "Skip"),
      notification.actions.orEmpty().map { it.title.toString() },
    )
    assertNotNull(notification.contentIntent)
    assertNotNull(notification.deleteIntent)
  }

  private fun expectedEightAmDueText(context: Context): String =
    if (DateFormat.is24HourFormat(context)) "Due 08:00" else "Due 8:00\u00A0am"

  private fun sampleDose(
    id: Long,
    name: String,
    strength: String,
    dueAt: LocalDateTime,
  ): Dose = Dose(
    scheduleId = id,
    medication = Medication(
      id = id,
      name = name,
      strength = strength,
      form = MedicationForm.Tablet,
      unit = "tablet",
    ),
    scheduledAt = dueAt,
    fireAt = Instant.parse("2026-12-15T08:00:00Z"),
    amount = Amount.parse("1"),
    missedAt = Instant.parse("2026-12-16T00:00:00Z"),
  )
}
