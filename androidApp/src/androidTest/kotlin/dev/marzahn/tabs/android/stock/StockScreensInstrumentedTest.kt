package dev.marzahn.tabs.android.stock

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.reminders.ReminderIntents
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toLocalDateTime
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class StockScreensInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  private val intakeRepository = GlobalContext.get().get<IntakeRepository>()
  private val medicationRepository = GlobalContext.get().get<MedicationRepository>()
  private val scheduleRepository = GlobalContext.get().get<ScheduleRepository>()
  private val stockRepository = GlobalContext.get().get<StockRepository>()
  private val navigator = GlobalContext.get().get<TabsNavigator>()
  private val seededIds = mutableListOf<Long>()

  @Before
  fun setUp() {
    GlobalContext.get().get<FirstRunStorage>().markCompleted()
  }

  @After
  fun tearDown() = runBlocking {
    seededIds.forEach { medicationId ->
      intakeRepository.getForMedication(medicationId).forEach { intakeRepository.deleteById(it.id) }
      medicationRepository.delete(medicationId)
    }
  }

  @Test
  fun settingStockKeepsTheFormsUnsavedChangesAndWhatWasTypedWhenThePhoneTurns() {
    val samplex = seedAsNeeded()
    launchAt(EditMedication(samplex.id)).use { scenario ->
      awaitText("Set stock")
      compose.onNode(hasSetTextAction() and hasText(SAVED_STRENGTH)).performTextReplacement("400 mg")
      clickText("Set stock")

      awaitCountField()
      compose.onNode(countField).performTextInput("10")
      compose.onNode(hasContentDescription("Add a half")).performClick()
      scenario.recreate()
      awaitCountField()
      compose.onNode(countField and hasText("10")).assertExists()
      compose.onNode(hasContentDescription("Add a half")).assertIsSelected()

      clickText("Close")
      awaitText("Discard this count?")
      clickText("Keep editing")
      clickText("Save")
      awaitText("Stock set: 10½ tablets left.")

      clickText("Back")
      awaitText("10½ tablets left")
      compose.onNode(hasSetTextAction() and hasText("400 mg")).assertExists()
    }
  }

  @Test
  fun doubleTappingOutOfStockKeepsTheFormsUnsavedChanges() {
    val samplex = seedAsNeeded()
    launchAt(EditMedication(samplex.id)).use {
      awaitText("Set stock")
      compose.onNode(hasSetTextAction() and hasText(SAVED_STRENGTH)).performTextReplacement("400 mg")
      clickText("Set stock")
      awaitCountField()
      doubleTap("Close")
      awaitText("400 mg")

      runBlocking { setCount(samplex.id, "10") }
      clickText("10 tablets left")
      awaitText("Stop keeping stock")
      doubleTap("Back")
      awaitText("400 mg")
    }
  }

  @Test
  fun correctingAndStoppingStockShowInEditAndInMedications() {
    val samplex = seedAsNeeded(count = "10")
    launchAt(Medications).use {
      awaitText("10 tablets left")
      clickText("10 tablets left")
      awaitText("Add a refill or change the count")
      clickText("10 tablets left")
      clickText("Enter a new count")
      awaitCountField()
      compose.onNode(countField).performTextInput("0")
      clickText("Save")
      awaitText("Stock set: none left.")
      clickText("Stop keeping stock")
      awaitText("Stop keeping stock?")
      clickText("Stop")
      awaitText("Tabs no longer keeps stock of ${samplex.name}.")
      awaitText("Set stock")
      clickText("Close")
      awaitText("As needed")
      compose.onNode(hasText("None left", substring = true)).assertDoesNotExist()
    }
  }

  @Test
  fun changedUnitAndDeleteSayWhatHappensToStock() {
    val samplex = seedAsNeeded(count = "10")
    launchAt(EditMedication(samplex.id)).use {
      awaitText("10 tablets left")
      compose.onNode(hasSetTextAction() and hasText("tablet")).performTextReplacement("ml")
      awaitText(
        "Saving the new unit stops this medication's stock, because it was counted in tablets. " +
          "You can enter a new count after saving.",
      )
      compose.onNode(hasText("10 tablets left") and hasText("Save the new unit first.")).assertIsNotEnabled()
      compose.onNode(hasText("Delete medication")).performScrollTo().performClick()
      awaitText("It has no intakes yet. It and its stock are deleted, and this can't be undone.")
    }
  }

  @Test
  fun takingADoseFromItsReminderLowersStock() {
    val medicationId = takeFromReminder(count = "3", amount = "2")
    launchAt(Stock(medicationId)).use { awaitText("1 tablet left") }
  }

  @Test
  fun takingMoreThanWasCountedShowsTheExcess() {
    val medicationId = takeFromReminder(count = "1", amount = "2")
    launchAt(Stock(medicationId)).use {
      awaitText("None left")
      awaitText(
        "1 tablet more taken than counted, which comes off your next refill. " +
          "If your count was wrong, enter a new one.",
      )
      compose.onNode(hasContentDescription("If your count was wrong", substring = true)).assertExists()
    }
    launchAt(EditMedication(medicationId)).use { awaitText("1 tablet more taken than counted") }
  }

  @Test
  fun archivedMedicationShowsItsStockAndOpensNothing() {
    val samplex = seedAsNeeded(count = "10")
    runBlocking { medicationRepository.archive(samplex.id) }
    launchAt(Medications).use {
      awaitText("10 tablets left")
      val row = compose.onNode(hasText("10 tablets left")).fetchSemanticsNode()
      val clickable = generateSequence(row) { node -> node.parent }
        .firstOrNull { node -> SemanticsActions.OnClick in node.config }
      assertNull(clickable)
    }
  }

  private fun takeFromReminder(count: String, amount: String): Long {
    val timeZone = GlobalContext.get().get<TimeZoneProvider>().current()
    val soon = (GlobalContext.get().get<Clock>().now() + 2.minutes).toLocalDateTime(timeZone)
    val dueAt = LocalDateTime(soon.date, LocalTime(soon.hour, soon.minute))
    val medicationId = seedDue(dueAt, amount, count)
    val reminderTap = Intent(ApplicationProvider.getApplicationContext<Context>(), MainActivity::class.java)
      .putExtra(ReminderIntents.EXTRA_DUE_AT_ISO, dueAt.toString())
    ActivityScenario.launch<MainActivity>(reminderTap).use {
      awaitText("Take")
      clickText("Take")
      awaitText("All answered")
    }
    return medicationId
  }

  private fun seedDue(dueAt: LocalDateTime, amount: String, count: String): Long = runBlocking {
    val medication = scheduleRepository.addMedicationWithSchedule(
      medication = tablets("Examplin", isAsNeeded = false),
      times = listOf(ScheduleTime(dueAt.time, Amount.parse(amount))),
      dayPattern = DayPattern.Daily,
      startDate = dueAt.date,
      endDate = null,
    ).medication
    seededIds += medication.id
    setCount(medication.id, count)
    medication.id
  }

  private fun seedAsNeeded(count: String? = null): Medication = runBlocking {
    medicationRepository.add(tablets("Samplex", isAsNeeded = true)).also { medication ->
      seededIds += medication.id
      if (count != null) setCount(medication.id, count)
    }
  }

  private fun tablets(name: String, isAsNeeded: Boolean) = Medication(
    name = name,
    strength = SAVED_STRENGTH,
    form = MedicationForm.Tablet,
    unit = "tablet",
    isAsNeeded = isAsNeeded,
  )

  private fun launchAt(route: TabsRoute): ActivityScenario<MainActivity> =
    ActivityScenario.launch(MainActivity::class.java).onActivity { navigator.navigate(route) }

  private suspend fun setCount(medicationId: Long, count: String) =
    stockRepository.setCount(medicationId, StockQuantity.of(Amount.parse(count)))

  private fun doubleTap(label: String) =
    compose.onNode(hasContentDescription(label) and hasClickAction()).performTouchInput { doubleClick() }

  private fun awaitCountField() = compose.waitUntilExactlyOneExists(countField, SCREEN_UPDATE_TIMEOUT_MS)

  private fun awaitText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), SCREEN_UPDATE_TIMEOUT_MS)

  private fun clickText(label: String) {
    val target = (hasText(label) or hasContentDescription(label)) and hasClickAction()
    compose.waitUntilExactlyOneExists(target, SCREEN_UPDATE_TIMEOUT_MS)
    compose.onNode(target).performClick()
  }

  private companion object {
    const val SAVED_STRENGTH = "200 mg"
    const val SCREEN_UPDATE_TIMEOUT_MS = 5_000L
    val countField = hasSetTextAction() and hasContentDescription("How much you have now, in tablets")
  }
}
