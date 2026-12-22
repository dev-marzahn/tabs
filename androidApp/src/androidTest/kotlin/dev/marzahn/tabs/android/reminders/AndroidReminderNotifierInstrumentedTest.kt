package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.app.NotificationChannel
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
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class AndroidReminderNotifierInstrumentedTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
  private val fireAt = Instant.parse("2026-12-15T08:00:00Z")
  private val single = ReminderGroup(dueAt, fireAt, listOf(sampleDose(1L, "Examplin", "10 mg")))
  private val both = single.copy(doses = single.doses + sampleDose(2L, "Sampline", "5 mg"))
  private val shade = TestShade()
  private var use24Hour = DateFormat.is24HourFormat(context)
  private val notifier = AndroidReminderNotifier(
    context,
    ReminderTextFormatter(AndroidReminderStrings(context)),
    restoreId = { 0 },
    is24HourFormat = { use24Hour },
    shade = shade,
  )

  @Test
  fun multiDoseNotificationNeverNamesMedicationsAndKeepsIntentsAndActions() {
    notifier.show(both, snoozed = false, alert = true)
    val notification = shade.current()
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
    assertEquals(expectedEightAmDueText(), text)
    for (field in listOf(title, text, subText, textLines)) {
      assertFalse(field.contains("Examplin"))
      assertFalse(field.contains("Sampline"))
      assertFalse(field.contains("10 mg"))
      assertFalse(field.contains("5 mg"))
    }

    val systemNotifier = AndroidReminderNotifier(
      context,
      ReminderTextFormatter(AndroidReminderStrings(context)),
      restoreId = { 0 },
    )
    try {
      systemNotifier.show(both, snoozed = false, alert = true)
    } finally {
      systemNotifier.cancel(dueAt)
    }
  }

  @Test
  fun singleDoseNotificationNeverNamesMedicationAndKeepsActions() {
    notifier.show(single, snoozed = false, alert = true)
    val notification = shade.current()
    assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
    val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    assertEquals("1 medication due", title)
    assertEquals(expectedEightAmDueText(), text)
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
  fun restorationSetsSummaryOnlyAlertPolicyAndRepeatsAllowAllAlerts() {
    notifier.show(single, snoozed = false, alert = false)
    val restored = shade.current()
    assertEquals(Notification.GROUP_ALERT_SUMMARY, restored.groupAlertBehavior)
    assertNotNull(restored.group)
    assertEquals(0, restored.flags and Notification.FLAG_GROUP_SUMMARY)
    notifier.show(single, snoozed = false, alert = true)
    assertEquals(Notification.GROUP_ALERT_ALL, shade.current().groupAlertBehavior)
    assertEquals(0, shade.current().flags and Notification.FLAG_ONLY_ALERT_ONCE)
  }

  @Test
  fun refreshOnlyReplacesChangedCountSnoozeOrTimeFormat() {
    use24Hour = false
    notifier.show(both, snoozed = false, alert = true)
    val original = shade.current()
    notifier.show(both, snoozed = false, alert = false)
    assertSame(original, shade.current())
    use24Hour = true
    notifier.show(both, snoozed = false, alert = false)
    assertEquals("Due 08:00", shade.current().extras.getCharSequence(Notification.EXTRA_TEXT))
    notifier.show(single, snoozed = false, alert = false)
    assertEquals("1 medication due", shade.current().extras.getCharSequence(Notification.EXTRA_TITLE))
    notifier.show(single, snoozed = true, alert = false)
    val snoozed = shade.current()
    assertEquals("Due 08:00 · snoozed", snoozed.extras.getCharSequence(Notification.EXTRA_TEXT))
    notifier.show(single, snoozed = true, alert = false)
    assertSame(snoozed, shade.current())
  }

  @Test
  fun refreshRepairsMissingActionsButLeavesValidNotificationAlone() {
    notifier.show(single, snoozed = false, alert = true)
    val active = shade.current()
    assertEquals(3, active.actions.size)
    notifier.show(single, snoozed = false, alert = false)
    assertSame(active, shade.current())

    active.actions = emptyArray()
    assertTrue(shade.current().actions.isEmpty())
    notifier.show(single, snoozed = false, alert = false)
    assertNotSame(active, shade.current())
    assertEquals(3, shade.current().actions.size)
  }

  private inner class TestShade : ReminderShade {
    private val posted = mutableMapOf<Int, Notification>()

    override fun canPost(): Boolean = true

    override fun ensureChannel(channel: NotificationChannel) = Unit

    override fun active(id: Int): Notification? = posted[id]

    override fun post(id: Int, notification: Notification) {
      posted[id] = notification
    }

    override fun cancel(id: Int) {
      posted.remove(id)
    }

    override fun cancelAll() = posted.clear()

    fun current(): Notification = posted.getValue(ReminderIntents.notificationId(dueAt))
  }

  private fun expectedEightAmDueText(): String = if (use24Hour) "Due 08:00" else "Due 8:00 am"

  private fun sampleDose(id: Long, name: String, strength: String): Dose = Dose(
    scheduleId = id,
    medication = Medication(
      id = id,
      name = name,
      strength = strength,
      form = MedicationForm.Tablet,
      unit = "tablet",
    ),
    scheduledAt = dueAt,
    fireAt = fireAt,
    amount = Amount.parse("1"),
    missedAt = Instant.parse("2026-12-16T00:00:00Z"),
  )
}
