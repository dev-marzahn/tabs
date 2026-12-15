package dev.marzahn.tabs.ui.addmedication

import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SavedMedicationNoticeHolderTest {

  @Test
  fun postEmitsNoticeWithIncrementingIdsAndReminderStatus() {
    val holder = SavedMedicationNoticeHolder()
    assertNull(holder.notice.value)

    val nextDose = LocalDateTime(2026, 12, 15, 21, 0)
    holder.post(medicationName = "Examplin", nextDoseAt = nextDose)
    val first = assertNotNull(holder.notice.value)
    assertEquals("Examplin", first.medicationName)
    assertEquals(nextDose, first.nextDoseAt)
    assertTrue(first.reminderScheduled)

    holder.post(medicationName = "Sampline", nextDoseAt = null, reminderScheduled = false)
    val second = assertNotNull(holder.notice.value)
    assertTrue(second.id > first.id)
    assertEquals("Sampline", second.medicationName)
    assertNull(second.nextDoseAt)
    assertFalse(second.reminderScheduled)
  }

  @Test
  fun consumeClearsMatchingNoticeImmediatelySoReentryDoesNotReplayIt() {
    val holder = SavedMedicationNoticeHolder()
    holder.post(medicationName = "Examplin", nextDoseAt = LocalDateTime(2026, 12, 16, 8, 0))
    val posted = assertNotNull(holder.notice.value)

    holder.consume(posted.id)

    assertNull(holder.notice.value)
  }

  @Test
  fun consumeIgnoresStaleIdWhenNewerNoticeHasArrived() {
    val holder = SavedMedicationNoticeHolder()
    holder.post(medicationName = "Examplin", nextDoseAt = LocalDateTime(2026, 12, 16, 8, 0))
    val first = assertNotNull(holder.notice.value)

    holder.post(medicationName = "Sampline", nextDoseAt = LocalDateTime(2026, 12, 16, 9, 0))
    val second = assertNotNull(holder.notice.value)

    holder.consume(first.id)

    assertEquals(second, holder.notice.value)
  }

  @Test
  fun markReminderScheduledUpdatesMatchingNoticeAndIgnoresStaleId() {
    val holder = SavedMedicationNoticeHolder()
    holder.post(medicationName = "Examplin", nextDoseAt = null, reminderScheduled = false)
    val first = assertNotNull(holder.notice.value)

    holder.markReminderScheduled(first.id + 1)
    assertFalse(assertNotNull(holder.notice.value).reminderScheduled)

    holder.markReminderScheduled(first.id)
    assertTrue(assertNotNull(holder.notice.value).reminderScheduled)
  }
}
