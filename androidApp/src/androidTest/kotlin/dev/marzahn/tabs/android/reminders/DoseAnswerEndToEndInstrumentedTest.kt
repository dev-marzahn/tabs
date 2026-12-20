package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.grantNotifications
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DoseAnswerEndToEndInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  @Test
  fun openingReminderAndAnsweringAllDosesRecordsIntakesAndCancelsReminder() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    grantNotifications(context)
    val koin = GlobalContext.get()
    val clock = koin.get<Clock>()
    val timeZone = koin.get<TimeZoneProvider>().current()
    val dueAt = (clock.now() + 2.minutes).toLocalDateTime(timeZone).let {
      LocalDateTime(it.date, LocalTime(it.hour, it.minute))
    }
    val fireAt = dueAt.toInstant(timeZone)
    val stateStore = koin.get<ReminderStateStore>()
    val notifier = koin.get<ReminderNotifier>()
    val intakeRepository = koin.get<IntakeRepository>()
    val notificationManager = context.getSystemService(NotificationManager::class.java)
    val notificationId = ReminderIntents.notificationId(dueAt)

    val scheduleIds = seedThreeMedications(dueAt)
    val dueDoses = runBlocking { koin.get<Doses>().dueAt(fireAt, timeZone) }
      .filter { it.scheduleId in scheduleIds }
    assertEquals(3, dueDoses.size)

    notifier.show(
      ReminderGroup(dueAt = dueAt, fireAt = fireAt, doses = dueDoses),
      snoozed = false,
      alert = true,
    )
    stateStore.writeAll(
      listOf(
        ActiveReminder(
          dueAt = dueAt,
          phase = ReminderPhase.Repeating(repeatsSent = 0, nextRepeatAt = fireAt + ReminderCoordinator.REPEAT_INTERVAL),
        ),
      ),
    )
    assertTrue(stateStore.readAll().any { it.dueAt == dueAt })
    compose.waitUntil("the Reminder is in the shade", SYSTEM_UPDATE_TIMEOUT_MS) {
      notificationManager.postedReminder(notificationId) != null
    }

    val reminder = requireNotNull(notificationManager.postedReminder(notificationId))
    assertEquals("3 medications due", reminder.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    reminder.contentIntent.send()
    compose.waitUntilExactlyOneExists(hasText("3 doses left to answer"), SCREEN_UPDATE_TIMEOUT_MS)
    compose.onNodeWithText("Examplin 10 mg", substring = true).assertExists()
    answerFirst("Take")
    compose.waitUntilExactlyOneExists(hasText("2 doses left to answer"), SCREEN_UPDATE_TIMEOUT_MS)
    answerFirst("Skip")
    compose.waitUntilExactlyOneExists(hasText("1 dose left to answer"), SCREEN_UPDATE_TIMEOUT_MS)
    answerFirst("Take")
    compose.waitUntilExactlyOneExists(hasText("All answered"), SCREEN_UPDATE_TIMEOUT_MS)

    val recorded = runBlocking { intakeRepository.getAll() }
      .filter { it.dose?.scheduleId in scheduleIds }
    assertEquals(3, recorded.size)
    assertEquals(2, recorded.count { it is Intake.Taken })
    assertEquals(1, recorded.count { it is Intake.Skipped })
    compose.waitUntil("the Reminder is gone from the shade and the store", SYSTEM_UPDATE_TIMEOUT_MS) {
      notificationManager.postedReminder(notificationId) == null && stateStore.readAll().none { it.dueAt == dueAt }
    }
  }

  private fun NotificationManager.postedReminder(notificationId: Int): Notification? =
    activeNotifications.firstOrNull { it.id == notificationId }?.notification

  private fun answerFirst(label: String) {
    compose.onAllNodes(hasText(label) and hasClickAction())[0].performClick()
  }

  private fun seedThreeMedications(dueAt: LocalDateTime): Set<Long> = runBlocking {
    val koin = GlobalContext.get()
    val medicationRepository = koin.get<MedicationRepository>()
    val scheduleRepository = koin.get<ScheduleRepository>()
    val specs = listOf(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet") to "1",
      Medication(name = "Sampline", strength = "5 mg/5 ml", form = MedicationForm.Liquid, unit = "ml") to "2.5",
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule") to "1",
    )
    specs.map { (medication, amountText) ->
      val saved = medicationRepository.add(medication)
      scheduleRepository.add(
        medicationId = saved.id,
        times = listOf(ScheduleTime(time = dueAt.time, amount = Amount.parse(amountText))),
        dayPattern = DayPattern.Daily,
        startDate = dueAt.date,
      ).id
    }.toSet()
  }

  private companion object {
    const val SYSTEM_UPDATE_TIMEOUT_MS = 5_000L
    const val SCREEN_UPDATE_TIMEOUT_MS = 5_000L
  }
}
