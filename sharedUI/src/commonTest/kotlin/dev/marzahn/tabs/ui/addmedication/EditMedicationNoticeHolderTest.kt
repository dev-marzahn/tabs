package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeKind.ChangedReminders
import kotlin.test.Test
import kotlin.test.assertEquals

class EditMedicationNoticeHolderTest {

  @Test
  fun aLaterNoticeWaitsBehindAnUnresolvedReminderFailure() {
    val holder = EditMedicationNoticeHolder()
    val archive = ChangedReminders(EditAction.Archived, "Examplin", remindersUpdated = false)
    val deletion = ChangedReminders(EditAction.Deleted, "Demoxil")
    holder.post(archive)
    holder.post(deletion)

    val failure = holder.notices.value.first()
    assertEquals(archive, failure.kind)

    holder.markRemindersUpdated(failure.id)
    assertEquals(archive.copy(remindersUpdated = true), holder.notices.value.first().kind)

    holder.consume(failure.id)
    assertEquals(deletion, holder.notices.value.single().kind)
  }
}
