package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.addmedication.EditMedicationNoticeKind.ChangedReminders
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.SaveInFront
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlin.test.Test
import kotlin.test.assertEquals

class EditMedicationNoticeHolderTest {

  @Test
  fun whatAnEditLeavesWithIsSaidOnMedicationsOrOnATodayThatWaitedForIt() {
    val form = EditMedication(42L)
    val screenByWaiting = mapOf(false to Medications, true to Home)

    screenByWaiting.forEach { (isTodayWaiting, screen) ->
      val holder = EditMedicationNoticeHolder().apply { post(EditMedicationNoticeKind.Gone) }
      val navigator = TabsNavigator().apply { attach(mutableListOf(Home, Medications, form)) }
      navigator.saveInFront = SaveInFront.Running
      if (isTodayWaiting) navigator.showTopOfToday()

      navigator.finishEditMedication(form, holder)

      assertEquals(screen, holder.notices.value.single().screen)
    }
  }

  @Test
  fun anEditAfterTodayWasOpenedIsStillSaidOnMedications() {
    val form = EditMedication(42L)
    val holder = EditMedicationNoticeHolder().apply { post(EditMedicationNoticeKind.Gone) }
    val navigator = TabsNavigator().apply { attach(mutableListOf(Home)) }
    navigator.showTopOfToday()
    navigator.navigate(Medications)
    navigator.navigate(form)

    navigator.finishEditMedication(form, holder)

    assertEquals(Medications, holder.notices.value.single().screen)
  }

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
