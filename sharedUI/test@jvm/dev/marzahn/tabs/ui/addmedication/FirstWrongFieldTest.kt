package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.stock.stockUiModule
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

private const val LARGE_FONT_SCALE = 2f

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class FirstWrongFieldTest {
  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun savingWithoutANameGoesBackUpToTheWholeNameField() = runComposeUiTest {
    showAddMedication(name = "")

    saveFromTheEndOfTheForm(lastText = "Ends (optional)", fieldAbove = "Name")

    onNodeWithText("Name").assertIsFocused().assertIsWhollyInView()
  }

  @Test
  fun savingWithoutAFormGoesBackUpToTheWholeFormField() = runComposeUiTest {
    showAddMedication(name = "Examplin")

    saveFromTheEndOfTheForm(lastText = "Ends (optional)", fieldAbove = "Form")

    onNodeWithText("Form").assertIsFocused().assertIsWhollyInView()
  }

  @Test
  fun savingAnEndDateBeforeTheStartDateGoesBackUpToBothDates() = runComposeUiTest {
    showEditMedication(startDate = LocalDate(2026, 12, 23), endDate = LocalDate(2026, 12, 22), LARGE_FONT_SCALE)

    saveFromTheEndOfTheForm(lastText = "You can delete it until it has an intake.", fieldAbove = "Starts")

    onNodeWithText("Ends (optional)").assertIsFocused().assertIsWhollyInView()
    onNodeWithText("Starts").assertIsWhollyInView()
  }

  @Test
  fun savingWhileTheWrongFieldIsStillOpeningGoesDownToTheWholeField() = runComposeUiTest {
    showAddMedication(name = "Examplin", ::fillValidTablet)
    onNodeWithText("Every few days").performScrollTo()

    mainClock.autoAdvance = false
    onNodeWithText("Every few days").performClick()
    mainClock.advanceTimeByFrame()
    onNodeWithText("Save").performClick()
    mainClock.autoAdvance = true

    onNodeWithText("Every … days").assertIsFocused().assertIsWhollyInView()
  }

  private fun ComposeUiTest.showAddMedication(name: String, fillIn: (AddMedicationViewModel) -> Unit = {}) {
    val viewModel = AddMedicationHarness().viewModel
    viewModel.choose(MedicationChoice(name))
    fillIn(viewModel)
    showForm {
      AddMedicationScreen(onClose = {}, onSaveComplete = {}, viewModel = viewModel, search = { emptyList() })
    }
  }

  private suspend fun ComposeUiTest.showEditMedication(startDate: LocalDate, endDate: LocalDate, fontScale: Float) {
    val harness = EditMedicationHarness(now = Instant.parse("2026-12-15T10:00:00Z"))
    val medicationId = harness.scheduleRepository.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", strength = null, form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = startDate,
    ).medication.id
    val viewModel = harness.createViewModel(medicationId)
    viewModel.onEvent(AddMedicationEvent.EndDateSelected(endDate))
    showForm(fontScale) {
      EditMedicationScreen(
        medicationId,
        onClose = {},
        onFinish = {},
        onSetStock = {},
        onShowStock = {},
        viewModel = viewModel,
      )
    }
  }

  private fun ComposeUiTest.showForm(fontScale: Float = 1f, content: @Composable () -> Unit) = setContent {
    CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale)) {
      ProvideScreenTitleFocus(stockUiModule) {
        TabsTheme { Box(Modifier.requiredSize(width = 400.dp, height = 560.dp)) { content() } }
      }
    }
  }

  private fun ComposeUiTest.saveFromTheEndOfTheForm(lastText: String, fieldAbove: String) {
    onNodeWithText(lastText).performScrollTo()
    onNodeWithText(fieldAbove).assertIsNotDisplayed()
    onNodeWithText("Save").performClick()
  }

  private fun SemanticsNodeInteraction.assertIsWhollyInView() {
    val node = fetchSemanticsNode()
    assertEquals(node.size.height.toFloat(), node.boundsInRoot.height)
  }
}
