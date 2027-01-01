package dev.marzahn.tabs.android.medications

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runEmptyComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.assertListDisplaysText
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.medications.RestoreNotice
import dev.marzahn.tabs.ui.medications.RestoreOutcome
import dev.marzahn.tabs.ui.medications.formatRestoreMessage
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.schedule_time_label
import dev.marzahn.tabs.ui.time.readSystem24HourFormat
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.getString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalTestApi::class)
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
  fun emptyStateAddMedicationButtonOpensAddMedication() = runEmptyComposeUiTest {
    val koin = GlobalContext.get()
    val medicationRepository = koin.get<MedicationRepository>()
    val navigator = koin.get<TabsNavigator>()
    assertTrue("Run on an empty test device", runBlocking { medicationRepository.getAll().isEmpty() })

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { navigator.navigate(Medications) }
      waitUntilExactlyOneExists(hasText("No medications yet"), WINDOW_UPDATE_TIMEOUT_MS)
      onNodeWithText("Add medication").performClick()
      waitUntil("navigates to AddMedication", WINDOW_UPDATE_TIMEOUT_MS) {
        navigator.currentRoute == AddMedication
      }
      assertEquals(AddMedication, navigator.currentRoute)
    }
  }

  @Test
  fun activeRowOpensEditMedicationArchivedRowOpensNothingAndRestoreShowsSnackbar() = runEmptyComposeUiTest {
    val koin = GlobalContext.get()
    val navigator = koin.get<TabsNavigator>()
    val seeded = seedMedications(
      medicationRepository = koin.get(),
      scheduleRepository = koin.get(),
    )

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { navigator.navigate(Medications) }
      waitUntilExactlyOneExists(hasText("Examplin 10 mg"), WINDOW_UPDATE_TIMEOUT_MS)
      onNodeWithText("Mon, Thu", substring = true).assertIsDisplayed()
      assertListDisplaysText("As needed")
      assertListDisplaysText("Archived")
      assertListDisplaysText("Placebrin 1 mg")
      val archivedNode = onNodeWithText("Placebrin 1 mg").fetchSemanticsNode()
      val clickableAncestor = generateSequence(archivedNode) { it.parent }
        .firstOrNull { SemanticsActions.OnClick in it.config }
      assertEquals(null, clickableAncestor)

      onNodeWithContentDescription("Restore ${seeded.placebrin.name}").performClick()
      waitUntilExactlyOneExists(hasText("${seeded.placebrin.name} restored."), WINDOW_UPDATE_TIMEOUT_MS)
      onNodeWithText("${seeded.placebrin.name} restored.").assertIsDisplayed()
      assertEquals(false, runBlocking { koin.get<MedicationRepository>().getById(seeded.placebrin.id)?.isArchived })
      assertEquals(Medications, navigator.currentRoute)

      onNode(hasScrollToIndexAction()).performScrollToIndex(0)
      onNodeWithText("Examplin 10 mg").performClick()
      waitUntil("navigates to EditMedication", WINDOW_UPDATE_TIMEOUT_MS) {
        navigator.currentRoute == EditMedication(seeded.examplin.id)
      }
    }
  }

  @Test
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

  private companion object {
    const val FIRST_RUN_PREFS_NAME = "tabs_first_run"
    const val FIRST_RUN_COMPLETED_KEY = "first_run_completed"
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
  }
}
