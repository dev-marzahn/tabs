package dev.marzahn.tabs.android.reminders

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.util.concurrent.TimeoutException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@RunWith(AndroidJUnit4::class)
class DoseAnswerEndToEndInstrumentedTest {

  @Test
  fun tappingReminderAndAnsweringAllDosesRecordsIntakesAndCancelsReminder() {
    val context = ApplicationProvider.getApplicationContext<Context>()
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
    assertTrue(awaitCondition { notificationManager.activeNotifications.any { it.id == notificationId } })
    assertTrue(stateStore.readAll().any { it.dueAt == dueAt })

    openReminderFromNotificationShade(notificationManager, notificationId)
    assertTrue(awaitVisibleText("Examplin 10 mg"))
    assertTrue(awaitVisibleText("3 doses left to answer"))
    clickFirstMatchingButton("Take")
    assertTrue(awaitVisibleText("2 doses left to answer"))
    clickFirstMatchingButton("Skip")
    assertTrue(awaitVisibleText("1 dose left to answer"))
    clickFirstMatchingButton("Take")
    assertTrue(awaitVisibleText("All answered"))

    val recorded = runBlocking { intakeRepository.getAll() }
      .filter { it.dose?.scheduleId in scheduleIds }
    assertEquals(3, recorded.size)
    assertEquals(2, recorded.count { it is Intake.Taken })
    assertEquals(1, recorded.count { it is Intake.Skipped })
    assertTrue(awaitCondition { notificationManager.activeNotifications.none { it.id == notificationId } })
    assertFalse(stateStore.readAll().any { it.dueAt == dueAt })
  }

  private fun openReminderFromNotificationShade(
    notificationManager: NotificationManager,
    notificationId: Int,
  ) {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
    assertTrue(awaitVisibleText("medications due"))
    val textNode = allWindowRoots().firstNotNullOfOrNull { root ->
      findNodeContainingText(root, "medications due")
    }
    val clickable = generateSequence(textNode) { it.parent }.firstOrNull { it.isClickable }
    if (clickable != null) {
      clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    } else {
      val active = notificationManager.activeNotifications.first { it.id == notificationId }
      active.notification.contentIntent.send()
    }
    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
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

  private fun clickFirstMatchingButton(label: String) {
    assertTrue(
      "Expected button '$label' to be visible",
      awaitCondition { allWindowRoots().any { root -> findClickableWithText(root, label) != null } },
    )
    val target = allWindowRoots().firstNotNullOfOrNull { root -> findClickableWithText(root, label) }
    requireNotNull(target).performAction(AccessibilityNodeInfo.ACTION_CLICK)
    InstrumentationRegistry.getInstrumentation().waitForIdleSync()
  }

  private fun findNodeContainingText(
    node: AccessibilityNodeInfo?,
    substring: String,
  ): AccessibilityNodeInfo? = when {
    node == null -> null
    node.text?.toString()?.contains(substring) == true -> node
    else -> (0 until node.childCount).firstNotNullOfOrNull { index ->
      findNodeContainingText(node.getChild(index), substring)
    }
  }

  private fun findClickableWithText(
    node: AccessibilityNodeInfo?,
    label: String,
  ): AccessibilityNodeInfo? = when {
    node == null -> null
    node.isClickable && containsExactText(node, label) -> node
    else -> (0 until node.childCount).firstNotNullOfOrNull { index ->
      findClickableWithText(node.getChild(index), label)
    }
  }

  private fun containsExactText(
    node: AccessibilityNodeInfo?,
    target: String,
  ): Boolean =
    node != null && (
      node.text?.toString() == target ||
        (0 until node.childCount).any { index -> containsExactText(node.getChild(index), target) }
      )

  private fun awaitCondition(condition: () -> Boolean): Boolean {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    if (condition()) return true
    return try {
      uiAutomation.executeAndWaitForEvent({}, { condition() }, WINDOW_UPDATE_TIMEOUT_MS)
      true
    } catch (_: TimeoutException) {
      condition()
    }
  }

  private fun awaitVisibleText(text: String): Boolean =
    awaitCondition { hasVisibleText(text) }

  private fun hasVisibleText(text: String): Boolean =
    allWindowRoots().any { root -> containsText(root, text) }

  private fun allWindowRoots(): List<AccessibilityNodeInfo> {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    return (uiAutomation.windows.mapNotNull { it.root } + listOfNotNull(uiAutomation.rootInActiveWindow))
  }

  private fun containsText(node: AccessibilityNodeInfo?, target: String): Boolean =
    node != null && (
      node.text?.toString()?.contains(target) == true ||
        (0 until node.childCount).any { index -> containsText(node.getChild(index), target) }
      )

  private companion object {
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
  }
}
