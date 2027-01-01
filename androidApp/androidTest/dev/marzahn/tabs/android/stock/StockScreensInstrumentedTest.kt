package dev.marzahn.tabs.android.stock

import android.content.Context
import android.content.Intent
import android.view.ViewConfiguration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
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
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.awaitSnackbarToPass
import dev.marzahn.tabs.android.awaitWindowFocus
import dev.marzahn.tabs.android.closeKeyboard
import dev.marzahn.tabs.android.grantExactAlarms
import dev.marzahn.tabs.android.grantNotifications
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
import dev.marzahn.tabs.ui.navigation.Home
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
  private lateinit var tabs: ActivityScenario<MainActivity>

  @Before
  fun setUp() {
    GlobalContext.get().get<FirstRunStorage>().markCompleted()
  }

  @After
  fun tearDown() = runBlocking {
    intakeRepository.getAll()
      .filter { it.medicationId in seededIds }
      .mapNotNull { it.dose }
      .forEach { intakeRepository.clearForDose(it) }
    seededIds.forEach { medicationRepository.delete(it) }
  }

  @Test
  fun settingStockKeepsTheFormsUnsavedChangesAndWhatWasTypedWhenThePhoneTurns() {
    val samplex = seedAsNeeded()
    launchAt(EditMedication(samplex.id)).use {
      bringIntoView(savedStrengthField).performTextReplacement(UNSAVED_STRENGTH)
      clickInForm("Set stock")

      awaitCountField()
      compose.onNode(countField).performTextInput("10")
      clickInForm("Add a half")
      turnPhone()
      awaitCountField()
      compose.onNode(countField and hasText("10")).assertExists()
      compose.onNode(hasContentDescription("Add a half")).assertIsOn()

      clickText("Close")
      awaitText("Discard this count?")
      clickText("Keep editing")
      clickText("Save")
      awaitText("Stock set: 10½ tablets left.")

      clickText("Back")
      bringIntoView(unsavedStrengthField).assertIsDisplayed()
      bringIntoView(clickable("10½ tablets left")).assertIsDisplayed()
    }
  }

  @Test
  fun doubleTappingOutOfStockKeepsTheFormsUnsavedChanges() {
    val samplex = seedAsNeeded()
    launchAt(EditMedication(samplex.id)).use {
      bringIntoView(savedStrengthField).performTextReplacement(UNSAVED_STRENGTH)
      clickInForm("Set stock")
      awaitCountField()
      doubleTap("Close")
      assertUnsavedChangesShowWithoutQuestion()

      runBlocking { stockRepository.setCount(samplex.id, tablets("10")) }
      clickInForm("10 tablets left")
      awaitText("Stop keeping stock")
      doubleTap("Back")
      assertUnsavedChangesShowWithoutQuestion()
    }
  }

  @Test
  fun correctingAndStoppingStockShowInEditAndInMedications() {
    val samplex = seedAsNeeded(count = tablets("10"))
    launchAt(Medications).use {
      awaitText("10 tablets left")
      clickText("10 tablets left")
      awaitText("Add a refill or change the count")
      clickInForm("10 tablets left")
      clickInForm("Enter a new count")
      awaitCountField()
      compose.onNode(countField).performTextInput("0")
      clickText("Save")
      compose.awaitSnackbarToPass("Stock set: none left.")
      clickInForm("Stop keeping stock")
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
  fun aTypedRefillSurvivesThePhoneTurningAndIsAddedOnce() {
    val samplex = seedAsNeeded(count = tablets("5"))
    launchAt(Stock(samplex.id)).use {
      awaitText("None added yet.")
      doubleTap("Add a refill")
      compose.awaitNode(refillField)
      clickText("Save")
      awaitText("Enter a quantity more than 0.")
      compose.onNode(refillField).performTextInput("28")
      turnPhone()
      compose.awaitNode(refillField and hasText("28"))
      compose.awaitNode(hasContentDescription("After this refill, 33 tablets left"))

      clickText("Close")
      awaitText("Discard this refill?")
      clickText("Keep editing")
      doubleTap("Save")
      awaitText("Refill added. 33 tablets left.")
      bringIntoView(hasContentDescription("28 tablets, added", substring = true)).assertIsDisplayed()

      clickText("Back")
      awaitText("Today")
    }
  }

  @Test
  fun removingAWrongRefillGivesTheStockWithoutIt() {
    val samplex = seedAsNeeded(count = tablets("5"))
    runBlocking { stockRepository.addRefill(samplex.id, Amount.parse("280")) }
    launchAt(Stock(samplex.id)).use {
      awaitText("285 tablets left")
      clickInForm("Remove the refill of 280 tablets")
      awaitText("Remove this refill?")
      compose.awaitNode(hasText("Stock goes from 285 tablets to 5 tablets.", substring = true))
      clickText("Cancel")
      clickInForm("Remove the refill of 280 tablets")
      clickText("Remove")
      awaitText("Refill removed. 5 tablets left.")
      awaitText("None added yet.")
    }
  }

  @Test
  fun changedUnitAndDeleteSayWhatHappensToStock() {
    val samplex = seedAsNeeded(count = tablets("10"))
    launchAt(EditMedication(samplex.id)).use {
      awaitText("10 tablets left")
      bringIntoView(hasSetTextAction() and hasText("tablet")).performTextReplacement("ml")
      val unitStopsStock = hasText(
        "Saving the new unit stops this medication's stock, because it was counted in tablets, " +
          "and deletes its low stock warning. You can enter a new count after saving.",
      )
      bringIntoView(unitStopsStock).assertIsDisplayed()
      bringIntoView(hasText("10 tablets left") and hasText("Save the new unit first.")).assertIsNotEnabled()
      clickInForm("Delete medication")
      awaitText("It has no intakes yet. It and its stock are deleted, and this can't be undone.")
    }
  }

  @Test
  fun aRefillFromTodaysWarningReturnsToTodayWithoutTheWarning() {
    keepPermissionNoticesOffToday()
    seedAsNeeded(count = StockQuantity.ZERO)
    launchAt(Home).use {
      awaitText("1 medication is running low")
      clickInForm("Add a refill of Samplex $SAVED_STRENGTH")
      compose.awaitNode(refillField)
      clickText("Close")
      awaitText("1 medication is running low")

      clickInForm("Add a refill of Samplex $SAVED_STRENGTH")
      compose.awaitNode(refillField)
      compose.onNode(refillField).performTextInput("28")
      clickText("Save")
      awaitText("Refill added to Samplex. 28 tablets left.")
      compose.waitUntilDoesNotExist(hasText("1 medication is running low"), SCREEN_UPDATE_TIMEOUT_MS)
    }
  }

  @Test
  fun aTypedWarningCountSurvivesThePhoneTurningAndWarnsOnceSaved() {
    val samplex = seedAsNeeded(count = tablets("5"))
    launchAt(Stock(samplex.id)).use {
      clickInForm("Low stock warning")
      compose.awaitNode(warningCountField)
      compose.onNode(warningCountField).performTextInput("10")
      turnPhone()
      compose.awaitNode(warningCountField and hasText("10"))
      clickText("Save")
      awaitText("Low stock warning saved.")
      awaitText("Under 10 tablets left")
      compose.awaitNode(hasContentDescription("running low, under the 10 tablets you set", substring = true))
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
    val samplex = seedAsNeeded(count = tablets("10"))
    runBlocking { medicationRepository.archive(samplex.id) }
    launchAt(Medications).use {
      awaitText("10 tablets left")
      val row = compose.onNode(hasText("10 tablets left")).fetchSemanticsNode()
      val clickable = generateSequence(row) { node -> node.parent }
        .firstOrNull { node -> SemanticsActions.OnClick in node.config }
      assertNull(clickable)
    }
  }

  private fun keepPermissionNoticesOffToday() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    grantNotifications(context)
    grantExactAlarms(context)
  }

  private fun takeFromReminder(count: String, amount: String): Long {
    val timeZone = GlobalContext.get().get<TimeZoneProvider>().current()
    val soon = (GlobalContext.get().get<Clock>().now() + 2.minutes).toLocalDateTime(timeZone)
    val dueAt = LocalDateTime(soon.date, LocalTime(soon.hour, soon.minute))
    val medicationId = seedDue(dueAt, amount, count)
    launch(openTabs().putExtra(ReminderIntents.EXTRA_DUE_AT_ISO, dueAt.toString())).use {
      awaitText("Take")
      clickText("Take")
      awaitText("All answered")
    }
    return medicationId
  }

  private fun seedDue(dueAt: LocalDateTime, amount: String, count: String): Long = runBlocking {
    val medication = scheduleRepository.addMedicationWithSchedule(
      medication = tabletMedication("Examplin", isAsNeeded = false),
      times = listOf(ScheduleTime(dueAt.time, Amount.parse(amount))),
      dayPattern = DayPattern.Daily,
      startDate = dueAt.date,
      endDate = null,
    ).medication
    seededIds += medication.id
    stockRepository.setCount(medication.id, tablets(count))
    medication.id
  }

  private fun seedAsNeeded(count: StockQuantity? = null): Medication = runBlocking {
    medicationRepository.add(tabletMedication("Samplex", isAsNeeded = true)).also { medication ->
      seededIds += medication.id
      if (count != null) stockRepository.setCount(medication.id, count)
    }
  }

  private fun tabletMedication(name: String, isAsNeeded: Boolean) = Medication(
    name = name,
    strength = SAVED_STRENGTH,
    form = MedicationForm.Tablet,
    unit = "tablet",
    isAsNeeded = isAsNeeded,
  )

  private fun launchAt(route: TabsRoute): ActivityScenario<MainActivity> =
    launch(openTabs()).onActivity { navigator.navigate(route) }

  private fun openTabs() = Intent(ApplicationProvider.getApplicationContext<Context>(), MainActivity::class.java)

  private fun launch(intent: Intent): ActivityScenario<MainActivity> =
    ActivityScenario.launch<MainActivity>(intent).also { tabs = it }

  private fun tablets(count: String) = StockQuantity.of(Amount.parse(count))

  private fun turnPhone() {
    tabs.recreate()
    compose.awaitWindowFocus(tabs, hasFocus = true)
  }

  private fun doubleTap(label: String) {
    awaitWithKeyboardClosed(clickable(label)).performTouchInput { doubleClick() }
    compose.mainClock.advanceTimeBy(ViewConfiguration.getDoubleTapTimeout().toLong())
  }

  private fun assertUnsavedChangesShowWithoutQuestion() {
    bringIntoView(unsavedStrengthField).assertIsDisplayed()
    compose.onNode(hasText("Discard your changes?")).assertDoesNotExist()
  }

  private fun awaitCountField() = compose.waitUntilExactlyOneExists(countField, SCREEN_UPDATE_TIMEOUT_MS)

  private fun awaitText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), SCREEN_UPDATE_TIMEOUT_MS)

  private fun clickText(label: String) {
    awaitWithKeyboardClosed(clickable(label)).performClick()
  }

  private fun clickInForm(label: String) {
    bringIntoView(clickable(label)).performClick()
  }

  private fun bringIntoView(target: SemanticsMatcher) = awaitWithKeyboardClosed(target).performScrollTo()

  private fun awaitWithKeyboardClosed(target: SemanticsMatcher): SemanticsNodeInteraction {
    compose.waitUntilExactlyOneExists(target, SCREEN_UPDATE_TIMEOUT_MS)
    compose.closeKeyboard(tabs)
    return compose.onNode(target)
  }

  private companion object {
    const val SAVED_STRENGTH = "200 mg"
    const val UNSAVED_STRENGTH = "400 mg"
    const val SCREEN_UPDATE_TIMEOUT_MS = 5_000L
    val countField = hasSetTextAction() and hasContentDescription("How much you have now, in tablets")
    val refillField = hasSetTextAction() and hasContentDescription("Quantity, in tablets")
    val warningCountField = hasSetTextAction() and hasContentDescription("Warn under this count, in tablets")
    val savedStrengthField = hasSetTextAction() and hasText(SAVED_STRENGTH)
    val unsavedStrengthField = hasSetTextAction() and hasText(UNSAVED_STRENGTH)

    fun clickable(label: String) = (hasText(label) or hasContentDescription(label)) and hasClickAction()
  }
}
