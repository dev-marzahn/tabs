package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.content.Context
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
  fun buildsAndPostsNotificationWithDeleteIntentPublicVersionAndThreeActions() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notifier = AndroidReminderNotifier(
      context,
      ReminderTextFormatter(
        AndroidReminderStrings(context),
        AndroidReminderTimeFormatter(context),
      ),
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
    assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)

    val actions = notification.actions.orEmpty()
    assertEquals(listOf("Take all", "Snooze", "Skip all"), actions.map { it.title.toString() })
    assertTrue(actions.all { it.actionIntent != null })

    val publicVersion = notification.publicVersion
    assertNotNull(publicVersion)
    val publicNotification = requireNotNull(publicVersion)
    assertEquals(Notification.VISIBILITY_PUBLIC, publicNotification.visibility)
    val publicTitle = publicNotification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    val publicText = publicNotification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    assertFalse(publicTitle.contains("Examplin"))
    assertFalse(publicTitle.contains("Sampline"))
    assertFalse(publicText.contains("Examplin"))
    assertFalse(publicText.contains("Sampline"))

    try {
      notifier.show(group, snoozed = false, alert = true)
    } finally {
      notifier.cancel(dueAt)
    }
  }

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
  )
}
