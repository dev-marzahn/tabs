package dev.marzahn.tabs.android.reminders

import android.app.Notification
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.IntakeRepository
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DoseAnswerEndToEndInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  private val reminders = RemindersOnTestClock(compose)
  private val stateStore = reminders.koin.get<ReminderStateStore>()

  @Test
  fun openingReminderAndAnsweringAllDosesRecordsIntakesAndCancelsReminder() {
    addThreeMedicationsDue()

    val reminder = reminders.fireNextAlarm(after = Duration.ZERO)
    assertEquals("3 medications due", reminder.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    awaitStored(listOf(reminders.dueAt))

    reminder.contentIntent.send()
    compose.waitUntilExactlyOneExists(hasText("3 doses left to answer"), SCREEN_UPDATE_TIMEOUT_MS)
    compose.onNodeWithText("Examplin 10 mg", substring = true).assertExists()
    answerFirst("Take")
    compose.waitUntilExactlyOneExists(hasText("2 doses left to answer"), SCREEN_UPDATE_TIMEOUT_MS)
    answerFirst("Skip")
    compose.waitUntilExactlyOneExists(hasText("1 dose left to answer"), SCREEN_UPDATE_TIMEOUT_MS)
    assertEquals(listOf(reminders.dueAt), stateStore.readAll().map { it.dueAt })
    answerFirst("Take")
    compose.waitUntilExactlyOneExists(hasText("All answered"), SCREEN_UPDATE_TIMEOUT_MS)

    val recorded = runBlocking { reminders.koin.get<IntakeRepository>().getAll() }
    assertEquals(3, recorded.size)
    assertEquals(2, recorded.count { it is Intake.Taken })
    assertEquals(1, recorded.count { it is Intake.Skipped })
    reminders.awaitGone()
    awaitStored(emptyList())
  }

  private fun awaitStored(dueTimes: List<LocalDateTime>) =
    compose.waitUntil("the store holds the Reminders due at $dueTimes", STORE_UPDATE_TIMEOUT_MS) {
      stateStore.readAll().map { it.dueAt } == dueTimes
    }

  private fun answerFirst(label: String) {
    compose.onAllNodes(hasText(label) and hasClickAction())[0].performClick()
  }

  private fun addThreeMedicationsDue() {
    reminders.addMedicationDue(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
      amount = "1",
    )
    reminders.addMedicationDue(
      Medication(name = "Sampline", strength = "5 mg/5 ml", form = MedicationForm.Liquid, unit = "ml"),
      amount = "2.5",
    )
    reminders.addMedicationDue(
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule"),
      amount = "1",
    )
  }

  private companion object {
    const val STORE_UPDATE_TIMEOUT_MS = 5_000L
    const val SCREEN_UPDATE_TIMEOUT_MS = 5_000L
  }
}
