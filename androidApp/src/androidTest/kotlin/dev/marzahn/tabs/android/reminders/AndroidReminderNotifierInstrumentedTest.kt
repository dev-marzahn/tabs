package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.R
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeoutException
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class AndroidReminderNotifierInstrumentedTest {
  @Test
  fun multiDoseNotificationNeverNamesMedicationsAndKeepsIntentsAndActions() {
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
    assertTrue(text.startsWith("Due "))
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
      ReminderTextFormatter(
        AndroidReminderStrings(context),
        AndroidReminderTimeFormatter(context),
      ),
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
    assertTrue(text.startsWith("Due "))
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

  @Test
  fun isShowingMatchesBuiltNotificationAndDetectsCountAndFormatChanges() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notificationManager = requireNotNull(
      context.getSystemService(NotificationManager::class.java),
    )
    var use24Hour = false
    val timeFormatter = ReminderTimeFormatter { time: LocalTime ->
      if (use24Hour) {
        "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
      } else {
        "${time.hour}:${time.minute.toString().padStart(2, '0')} AM"
      }
    }
    val notifier = AndroidReminderNotifier(
      context,
      ReminderTextFormatter(AndroidReminderStrings(context), timeFormatter),
    )
    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    val notificationId = ReminderIntents.notificationId(dueAt)
    val doseOne = sampleDose(id = 1L, name = "Examplin", strength = "10 mg", dueAt = dueAt)
    val doseTwo = sampleDose(id = 2L, name = "Sampline", strength = "5 mg", dueAt = dueAt)
    val twoDoseGroup = ReminderGroup(
      dueAt = dueAt,
      fireAt = Instant.parse("2026-12-15T08:00:00Z"),
      doses = listOf(doseOne, doseTwo),
    )
    val singleDoseGroup = twoDoseGroup.copy(doses = listOf(doseOne))

    notifier.ensureChannel()
    try {
      val built = notifier.buildNotification(twoDoseGroup, snoozed = false, alert = true)
      notificationManager.notify(notificationId, built)
      assertTrue(
        awaitNotificationCondition {
          notificationManager.activeNotifications.any { it.id == notificationId }
        },
      )

      assertTrue(notifier.isShowing(twoDoseGroup, snoozed = false))
      assertFalse(notifier.isShowing(singleDoseGroup, snoozed = false))
      assertFalse(notifier.isShowing(twoDoseGroup, snoozed = true))

      use24Hour = true
      assertFalse(notifier.isShowing(twoDoseGroup, snoozed = false))
      use24Hour = false
      assertTrue(notifier.isShowing(twoDoseGroup, snoozed = false))
    } finally {
      notifier.cancel(dueAt)
    }
  }

  @Test
  fun isShowingReturnsFalseWhenActiveNotificationHasUnexpectedActionCount() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notificationManager = requireNotNull(
      context.getSystemService(NotificationManager::class.java),
    )
    val timeFormatter = ReminderTimeFormatter { time: LocalTime ->
      "${time.hour}:${time.minute.toString().padStart(2, '0')} AM"
    }
    val notifier = AndroidReminderNotifier(
      context,
      ReminderTextFormatter(AndroidReminderStrings(context), timeFormatter),
    )
    val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
    val notificationId = ReminderIntents.notificationId(dueAt)
    val group = ReminderGroup(
      dueAt = dueAt,
      fireAt = Instant.parse("2026-12-15T08:00:00Z"),
      doses = listOf(sampleDose(id = 1L, name = "Examplin", strength = "10 mg", dueAt = dueAt)),
    )

    notifier.ensureChannel()
    try {
      val missingActions = Notification.Builder(context, AndroidReminderNotifier.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_tabs)
        .setContentTitle("1 medication due")
        .setContentText("Due 8:00 AM")
        .build()
      notificationManager.notify(notificationId, missingActions)
      assertTrue(
        awaitNotificationCondition {
          notificationManager.activeNotifications
            .firstOrNull { it.id == notificationId }
            ?.notification
            ?.actions
            .isNullOrEmpty()
        },
      )
      assertFalse(notifier.isShowing(group, snoozed = false))
    } finally {
      notifier.cancel(dueAt)
    }
  }

  private fun awaitNotificationCondition(condition: () -> Boolean): Boolean {
    if (condition()) return true
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    return try {
      uiAutomation.executeAndWaitForEvent({}, { condition() }, NOTIFICATION_SYNC_TIMEOUT_MS)
      true
    } catch (_: TimeoutException) {
      condition()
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

  private companion object {
    const val NOTIFICATION_SYNC_TIMEOUT_MS = 5_000L
  }
}
