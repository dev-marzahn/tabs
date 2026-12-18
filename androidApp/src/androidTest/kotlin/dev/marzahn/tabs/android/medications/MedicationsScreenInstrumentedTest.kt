package dev.marzahn.tabs.android.medications

import android.content.Context
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.schedule_time_label
import dev.marzahn.tabs.ui.time.readSystem24HourFormat
import org.jetbrains.compose.resources.getString
import androidx.compose.ui.test.v2.runEmptyComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import dev.marzahn.tabs.ui.medications.RestoreNotice
import dev.marzahn.tabs.ui.medications.RestoreOutcome
import dev.marzahn.tabs.ui.medications.formatRestoreMessage
import kotlinx.datetime.LocalDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.util.concurrent.TimeoutException

@RunWith(AndroidJUnit4::class)
class MedicationsScreenInstrumentedTest {
  private var previousFirstRunCompleted = false
  private val createdMedicationIds = mutableListOf<Long>()

  @Before
  fun setUp() {
    val koin = GlobalContext.get()
    val firstRunStorage = koin.get<FirstRunStorage>()
    previousFirstRunCompleted = firstRunStorage.isCompleted()
    firstRunStorage.markCompleted()
  }

  @After
  fun tearDown() {
    val koin = GlobalContext.get()
    val medicationRepository = koin.get<MedicationRepository>()
    runBlocking {
      for (id in createdMedicationIds) {
        if (medicationRepository.getById(id) != null) {
          medicationRepository.delete(id)
        }
      }
    }
    createdMedicationIds.clear()
    if (!previousFirstRunCompleted) {
      ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences(FIRST_RUN_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(FIRST_RUN_COMPLETED_KEY)
        .commit()
    }
  }

  @Test
  fun emptyStateAddMedicationButtonOpensAddMedication() {
    val koin = GlobalContext.get()
    val medicationRepository = koin.get<MedicationRepository>()
    val navigator = koin.get<TabsNavigator>()
    assertTrue("Run on an empty test device", runBlocking { medicationRepository.getAll().isEmpty() })

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { navigator.navigate(Medications) }
      assertTrue(awaitVisibleText("No medications yet"))
      val addButton = findClickableWithText("Add medication")
      assertNotNull(addButton)
      assertTrue(requireNotNull(addButton).performAction(AccessibilityNodeInfo.ACTION_CLICK))
      assertTrue(awaitCondition { navigator.currentRoute == AddMedication })
      assertEquals(AddMedication, navigator.currentRoute)
    }
  }

  @Test
  fun activeRowOpensEditMedicationArchivedRowOpensNothingAndRestoreShowsSnackbar() {
    val koin = GlobalContext.get()
    val navigator = koin.get<TabsNavigator>()
    val seeded = seedMedications(
      medicationRepository = koin.get(),
      scheduleRepository = koin.get(),
    )

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { navigator.navigate(Medications) }
      assertTrue(awaitVisibleText("Examplin 10 mg"))
      assertTrue(awaitVisibleText("Mon, Thu"))
      assertTrue(awaitVisibleText("As needed"))
      assertTrue(awaitVisibleText("Archived"))
      assertTrue(awaitVisibleText("Placebrin 1 mg"))

      val archivedTextNode = findNodeWithText("Placebrin 1 mg")
      assertNotNull(archivedTextNode)
      val clickableAncestor = generateSequence(archivedTextNode) { it.parent }
        .firstOrNull { it.isClickable }
      assertEquals(null, clickableAncestor)
      assertEquals(Medications, navigator.currentRoute)

      val restoreButton = requireNotNull(findClickableWithContentDescription("Restore ${seeded.placebrin.name}"))
      val bounds = Rect().also(restoreButton::getBoundsInScreen)
      InstrumentationRegistry.getInstrumentation().uiAutomation
        .executeShellCommand("input tap ${bounds.centerX()} ${bounds.centerY()}").close()
      val displayed = awaitVisibleText("${seeded.placebrin.name} restored.")
      assertEquals(false, runBlocking { koin.get<MedicationRepository>().getById(seeded.placebrin.id)?.isArchived })
      assertTrue(displayed)
      assertEquals(Medications, navigator.currentRoute)

      val examplinRow = findClickableWithText("Examplin 10 mg")
      assertTrue(requireNotNull(examplinRow).performAction(AccessibilityNodeInfo.ACTION_CLICK))
      assertTrue(awaitCondition { navigator.currentRoute == EditMedication(seeded.examplin.id) })
    }
  }

  @Test
  @OptIn(ExperimentalTestApi::class)
  fun scheduleTimeButtonsExposeTheSelectedTimeSeparatelyFromTheirLabel() = runEmptyComposeUiTest {
    val koin = GlobalContext.get()
    val navigator = koin.get<TabsNavigator>()
    val seeded = seedMedications(koin.get(), koin.get())
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { navigator.navigate(EditMedication(seeded.examplin.id)) }
      val label = runBlocking { getString(Res.string.schedule_time_label) }
      val is24Hour = readSystem24HourFormat(ApplicationProvider.getApplicationContext())
      val morning = formatClockTime(LocalTime(8, 0), is24Hour)
      val selectedTime = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, morning)
      waitUntilExactlyOneExists(hasContentDescription(label) and hasClickAction() and selectedTime, 5_000L)
    }
  }

  @Test
  fun restoreMessagesUseEachOutcomeCopy() {
    val next = LocalDateTime(2026, 3, 25, 21, 0)
    val cases = mapOf(
      RestoreOutcome.Scheduled(next) to "Placebrin restored. Its next dose is today at 21:00.",
      RestoreOutcome.ScheduleEnded to
        "Placebrin restored. Its schedule has ended, so it has no doses until you change its end date.",
      RestoreOutcome.AsNeeded to "Placebrin restored.",
      RestoreOutcome.ReminderFailed to
        "Placebrin restored, but Tabs couldn't set its reminders. Its doses still appear on Today.",
      RestoreOutcome.NextDoseUnavailable to "Placebrin restored. Tabs couldn't show its next dose.",
      RestoreOutcome.RestoreFailed to "Tabs couldn't restore Placebrin.",
    )
    val rendered = CompletableFuture<List<String>>()
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          val messages = cases.keys.map { outcome ->
            formatRestoreMessage(RestoreNotice(1, 1, "Placebrin", outcome, next.date), is24Hour = true)
          }
          SideEffect { rendered.complete(messages) }
        }
      }
      assertEquals(cases.values.toList(), rendered.get(WINDOW_UPDATE_TIMEOUT_MS, TimeUnit.MILLISECONDS))
    }
  }

  private fun seedMedications(
    medicationRepository: MedicationRepository,
    scheduleRepository: ScheduleRepository,
  ): SeededMedications = runBlocking {
    val examplin = scheduleRepository.addMedicationWithSchedule(
      medication = Medication(
        name = "Examplin",
        strength = "10 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
      ),
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(18, 0), Amount.parse("0.5")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 3, 1),
      endDate = null,
    ).medication
    val demoxil = scheduleRepository.addMedicationWithSchedule(
      medication = Medication(
        name = "Demoxil",
        strength = "250 mg",
        form = MedicationForm.Capsule,
        unit = "capsule",
      ),
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Weekdays(setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY)),
      startDate = LocalDate(2026, 3, 1),
      endDate = null,
    ).medication
    val samplex = medicationRepository.add(
      Medication(
        name = "Samplex",
        strength = "200 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )
    val placebrin = medicationRepository.add(
      Medication(
        name = "Placebrin",
        strength = "1 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )
    medicationRepository.archive(placebrin.id)
    createdMedicationIds += listOf(examplin.id, demoxil.id, samplex.id, placebrin.id)
    SeededMedications(examplin, placebrin)
  }

  private data class SeededMedications(
    val examplin: Medication,
    val placebrin: Medication,
  )

  private fun awaitVisibleText(text: String): Boolean =
    awaitCondition { findNodeWithText(text) != null }

  private fun findNodeWithText(text: String): AccessibilityNodeInfo? =
    allWindowRoots().firstNotNullOfOrNull { root ->
      findNode(root) { it.text?.toString()?.contains(text) == true }
    }

  private fun findClickableWithText(text: String): AccessibilityNodeInfo? {
    val node = findNodeWithText(text) ?: return null
    return generateSequence(node) { it.parent }.firstOrNull { it.isClickable }
  }

  private fun findClickableWithContentDescription(description: String): AccessibilityNodeInfo? {
    val node = allWindowRoots().firstNotNullOfOrNull { root ->
      findNode(root) { it.contentDescription?.toString() == description }
    } ?: return null
    return generateSequence(node) { it.parent }.firstOrNull { it.isClickable }
  }

  private fun findNode(
    node: AccessibilityNodeInfo?,
    predicate: (AccessibilityNodeInfo) -> Boolean,
  ): AccessibilityNodeInfo? = when {
    node == null -> null
    predicate(node) -> node
    else -> (0 until node.childCount).firstNotNullOfOrNull { index ->
      findNode(node.getChild(index), predicate)
    }
  }

  private fun awaitCondition(condition: () -> Boolean): Boolean {
    if (condition()) return true
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    return try {
      uiAutomation.executeAndWaitForEvent({}, { condition() }, WINDOW_UPDATE_TIMEOUT_MS)
      true
    } catch (_: TimeoutException) {
      condition()
    }
  }

  private fun allWindowRoots(): List<AccessibilityNodeInfo> {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    return uiAutomation.windows.mapNotNull { it.root } + listOfNotNull(uiAutomation.rootInActiveWindow)
  }

  private companion object {
    const val FIRST_RUN_PREFS_NAME = "tabs_first_run"
    const val FIRST_RUN_COMPLETED_KEY = "first_run_completed"
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
  }
}
