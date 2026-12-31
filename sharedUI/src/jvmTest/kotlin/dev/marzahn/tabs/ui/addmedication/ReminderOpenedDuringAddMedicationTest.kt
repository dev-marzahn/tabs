package dev.marzahn.tabs.ui.addmedication

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import dev.marzahn.tabs.ui.dose.closeDoses
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Page
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.ScreensOf
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.navigation.assertShownAlone
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ReminderOpenedDuringAddMedicationTest {
  private val harness = AddMedicationHarness()
  private val storage = CompletableDeferred<Unit>()
  private val doses = DoseAnswer(LocalDateTime(2026, 12, 15, 9, 0))
  private val backStack = mutableStateListOf<NavKey>(Home, AddMedication)
  private val navigator = TabsNavigator().apply { attach(backStack) }

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun itsDosesStayInFrontWhenTheSaveEndsOnceTheyShow() = runComposeUiTest {
    startSaving()

    navigator.showAtOnce(doses)
    advance(SWITCH_MILLIS)
    assertShownAlone("$doses")
    storage.complete(Unit)
    advanceToTheEnd()

    assertEquals(listOf(Home, AddMedication, doses), backStack.toList())
    assertDosesInFrontOfTheSavedMedication()
    assertClosingTheDosesEndsOnToday()
  }

  @Test
  fun itsDosesStayInFrontWhenTheSaveEndsBeforeTheyAreDrawn() = runComposeUiTest {
    startSaving()

    navigator.showAtOnce(doses)
    storage.complete(Unit)
    advanceToTheEnd()

    assertEquals(listOf(Home, doses), backStack.toList())
    assertDosesInFrontOfTheSavedMedication()
    assertClosingTheDosesEndsOnToday()
  }

  private fun ComposeUiTest.startSaving() {
    harness.scheduleDao.onBeforeTransaction = { storage.await() }
    harness.viewModel.choose(MedicationChoice("Examplin"))
    fillValidTablet(harness.viewModel)
    showScreens()
    harness.viewModel.onEvent(AddMedicationEvent.Save)
    assertTrue(harness.viewModel.uiState.value.isSaving)
  }

  private fun ComposeUiTest.assertDosesInFrontOfTheSavedMedication() {
    assertShownAlone("$doses")
    val stored = runBlocking { harness.medicationRepository.getAll() }
    assertEquals(listOf("Examplin"), stored.map { it.name })
  }

  private fun ComposeUiTest.assertClosingTheDosesEndsOnToday() {
    navigator.closeDoses(doses)
    advanceToTheEnd()

    assertEquals(listOf<NavKey>(Home), backStack.toList())
    assertShownAlone("$Home")
  }

  private fun ComposeUiTest.showScreens() {
    mainClock.autoAdvance = false
    setContent {
      ProvideScreenTitleFocus(navigator = navigator) {
        TabsTheme {
          val entries = rememberDecoratedNavEntries(backStack) { key ->
            NavEntry(key) { route ->
              if (route == AddMedication) {
                AddMedicationScreen(
                  onClose = navigator::closeAddMedication,
                  onSaveComplete = navigator::finishAddMedication,
                  viewModel = harness.viewModel,
                  search = { emptyList() },
                )
              } else {
                Page("$route")
              }
            }
          }
          ScreensOf(navigator, entries)
        }
      }
    }
    advanceToTheEnd()
  }
}
