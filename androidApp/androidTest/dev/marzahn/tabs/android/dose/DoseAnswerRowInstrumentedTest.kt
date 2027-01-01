package dev.marzahn.tabs.android.dose

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.assertStatusDirectlyBelowAmount
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.ui.dose.DoseAnswerScreen
import dev.marzahn.tabs.ui.dose.DoseAnswerViewModel
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DoseAnswerRowInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  private var fontScale by mutableFloatStateOf(1f)
  private val koin = GlobalContext.get()

  @Test
  fun atLargeFontScalesAnAnsweredRowsStatusSitsDirectlyBelowTheAmount() = withATakenAndASkippedDose {
    atEachLargeFontScale {
      compose.assertStatusDirectlyBelowAmount("Demoxil 250 mg", amount = "1 capsule", status = "Taken")
      compose.assertStatusDirectlyBelowAmount("Examplin 10 mg", amount = "1 tablet", status = "Skipped")
    }
  }

  @Test
  fun atLargeFontScalesARowBeingChangedKeepsItsStatusDirectlyBelowTheAmount() = withATakenAndASkippedDose {
    compose.onNodeWithText("Demoxil 250 mg").performClick()
    compose.waitUntilNodeCount(button("Skip"), count = 2, SCREEN_UPDATE_TIMEOUT_MS)

    atEachLargeFontScale {
      compose.assertStatusDirectlyBelowAmount("Demoxil 250 mg", amount = "1 capsule", status = "Taken")
    }
  }

  @Test
  fun anAmountTypedBeforeTabsWasStoppedNeverShowsUpForAnotherDose() {
    seedThreeDoses()
    var run by mutableStateOf<RunOfTabs?>(RunOfTabs(doseAnswerViewModel(), savedState = null))
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          run?.let { current ->
            CompositionLocalProvider(LocalSaveableStateRegistry provides current.saveableState) {
              TabsTheme {
                DoseAnswerScreen(dueAt = DUE_AT, onNavigateToToday = {}, viewModel = current.viewModel)
              }
            }
          }
        }
      }
      openAmountDialog("1 capsule")
      compose.onNode(hasSetTextAction()).performTextReplacement("5")

      val savedState = compose.runOnIdle { checkNotNull(run).saveableState.performSave().also { run = null } }
      compose.waitForIdle()
      compose.runOnIdle { run = RunOfTabs(doseAnswerViewModel(), savedState) }

      openAmountDialog("1 tablet")
      compose.onNode(hasSetTextAction()).assertTextContains("1")
    }
  }

  private fun openAmountDialog(amount: String) {
    compose.waitUntilAtLeastOneExists(button(amount), SCREEN_UPDATE_TIMEOUT_MS)
    compose.onAllNodes(button(amount)).onFirst().performClick()
    compose.waitUntilExactlyOneExists(hasSetTextAction(), SCREEN_UPDATE_TIMEOUT_MS)
  }

  private class RunOfTabs(val viewModel: DoseAnswerViewModel, savedState: Map<String, List<Any?>>?) {
    val saveableState = SaveableStateRegistry(savedState) { true }
  }

  private fun atEachLargeFontScale(verify: () -> Unit) {
    listOf(1.5f, 2f).forEach { scale ->
      compose.runOnIdle { fontScale = scale }
      compose.waitForIdle()
      verify()
    }
  }

  private fun withATakenAndASkippedDose(verify: () -> Unit) {
    seedThreeDoses()
    val viewModel = doseAnswerViewModel()
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            TabsTheme { DoseAnswerScreen(dueAt = DUE_AT, onNavigateToToday = {}, viewModel = viewModel) }
          }
        }
      }
      answerFirstUnanswered("Take", thenLeft = "2 doses left to answer")
      answerFirstUnanswered("Skip", thenLeft = "1 dose left to answer")
      verify()
    }
  }

  private fun doseAnswerViewModel() = DoseAnswerViewModel(
    dueAt = DUE_AT,
    doses = koin.get(),
    intakeRepository = koin.get(),
    clock = clockAt(LocalTime(8, 3)),
    timeZoneProvider = koin.get(),
    snooze = koin.get(),
    screenWrites = koin.get(),
    failedAnswers = koin.get(),
  )

  private fun answerFirstUnanswered(label: String, thenLeft: String) {
    compose.waitUntilAtLeastOneExists(button(label), SCREEN_UPDATE_TIMEOUT_MS)
    compose.onAllNodes(button(label)).onFirst().performClick()
    compose.waitUntilExactlyOneExists(hasText(thenLeft), SCREEN_UPDATE_TIMEOUT_MS)
  }

  private fun button(label: String) = hasText(label) and hasClickAction()

  private fun seedThreeDoses() = runBlocking {
    val schedules = ScheduleRepository(
      scheduleDao = koin.get(),
      scheduleVersioning = koin.get(),
      medicationDao = koin.get(),
      transactionRunner = koin.get(),
      reminderScheduler = koin.get(),
      clock = clockAt(LocalTime(7, 0)),
      timeZoneProvider = koin.get(),
    )
    listOf(
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule"),
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
      Medication(name = "Placebrin", strength = "1 mg", form = MedicationForm.Tablet, unit = "tablet"),
    ).forEach { medication ->
      schedules.addMedicationWithSchedule(
        medication = medication,
        times = listOf(ScheduleTime(DUE_AT.time, Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = DUE_AT.date,
        endDate = DUE_AT.date,
      )
    }
  }

  private fun clockAt(time: LocalTime) = object : Clock {
    override fun now(): Instant = LocalDateTime(DUE_AT.date, time).toInstant(koin.get<TimeZoneProvider>().current())
  }

  private companion object {
    val DUE_AT = LocalDateTime(2026, 12, 15, 8, 0)
    const val SCREEN_UPDATE_TIMEOUT_MS = 5_000L
  }
}
