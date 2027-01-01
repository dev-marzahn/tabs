package dev.marzahn.tabs.android.medications

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runEmptyComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.addmedication.AddMedicationScreen
import dev.marzahn.tabs.ui.addmedication.AddMedicationViewModel
import dev.marzahn.tabs.ui.theme.TabsSpacing
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koin.core.context.GlobalContext

@OptIn(ExperimentalTestApi::class)
class AddMedicationScreenInstrumentedTest {
  private val lunava = listOf(
    CatalogueEntry("Lunava modified-release tablets", "50mg", MedicationForm.Tablet, emptyList()),
    CatalogueEntry("Lunava oral solution", "250mg/5ml", MedicationForm.Liquid, emptyList()),
  )

  @Test
  fun aSaveThatFailedWhileTheFormWasOutOfSightIsSaidOnceItIsBack() = runEmptyComposeUiTest {
    val diskIsFull = CompletableDeferred<Unit>()
    val model = modelThatCannotSave(beforeFailing = diskIsFull::await)
    var isFormInSight by mutableStateOf(true)
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          if (isFormInSight) TabsTheme { AddMedicationScreen({}, {}, viewModel = model, search = { lunava }) }
        }
      }
      saveLunavaAsNeeded()
      runOnIdle { isFormInSight = false }
      waitForIdle()
      diskIsFull.complete(Unit)
      waitUntil(timeoutMillis = 5000) {!model.uiState.value.isSaving }

      runOnIdle { isFormInSight = true }

      waitUntilExactlyOneExists(hasText(SAVE_ERROR), 5000)
      onNodeWithText(SAVE_ERROR).assertIsDisplayed()
    }
  }

  @Test
  fun choosingAnotherMedicationLeavesTheSaveErrorBehind() = runEmptyComposeUiTest {
    val model = modelThatCannotSave()
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent { TabsTheme { AddMedicationScreen({}, {}, viewModel = model, search = { lunava }) } }
      }
      saveLunavaAsNeeded()
      onNodeWithText(SAVE_ERROR).assertIsDisplayed()
      onNodeWithContentDescription("Back").performClick()
      Espresso.closeSoftKeyboard()
      onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Use “Lunava” as typed"))
      onNodeWithText("Use “Lunava” as typed").performClick()
      onNodeWithText("Save").assertIsDisplayed()
      onNodeWithText(SAVE_ERROR).assertDoesNotExist()
    }
  }

  @Test
  fun onlyAdjacentMatchesHaveAHairlineGap() = runEmptyComposeUiTest {
    lateinit var spacing: TabsSpacing
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          TabsTheme {
            spacing = TabsTheme.spacing
            AddMedicationScreen({}, {}, search = { lunava })
          }
        }
      }
      searchLunava()
      Espresso.closeSoftKeyboard()
      waitForIdle()
      fun bounds(text: String) = onNodeWithText(text).fetchSemanticsNode().boundsInRoot
      val first = bounds("Lunava modified-release tablets")
      val second = bounds("Lunava oral solution")
      val header = bounds("Not listed?")
      val typed = bounds("Use “Lunava” as typed")
      with(density) {
        assertEquals(spacing.hairline.roundToPx(), (second.top - first.bottom).toInt())
        assertEquals(spacing.extraLarge.roundToPx(), (header.top - second.bottom).toInt())
        assertEquals(spacing.small.roundToPx(), (typed.top - header.bottom).toInt())
      }
    }
  }

  @Test
  fun editingTheQueryShowsTheFirstMatchAgain() = runEmptyComposeUiTest {
    val matches = List(40) { CatalogueEntry("Lunava $it", null, MedicationForm.Tablet, emptyList()) }
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent { TabsTheme { AddMedicationScreen({}, {}, search = { matches }) } }
      }
      val field = onNode(hasSetTextAction())
      field.performTextReplacement("lu")
      onNodeWithText("Lunava 0").assertIsDisplayed()
      onNode(hasScrollToIndexAction()).performScrollToIndex(20)
      onNodeWithText("Lunava 20").assertIsDisplayed()
      onNodeWithText("Lunava 0").assertDoesNotExist()
      field.performTextReplacement("lun")
      onNodeWithText("Lunava 0").assertIsDisplayed()
    }
  }

  @Test
  fun editingClearsMatchesImmediatelyAndLateAnswersCannotReplaceTheLatest() = runEmptyComposeUiTest {
    val pending = mutableMapOf<String, Continuation<List<CatalogueEntry>>>()
    fun answer(query: String, name: String) = runOnIdle {
      pending.getValue(query).resume(listOf(CatalogueEntry(name, null, MedicationForm.Tablet, emptyList())))
    }
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        activity.setContent {
          TabsTheme {
            AddMedicationScreen({}, {}, search = { query -> suspendCoroutine { pending[query] = it } })
          }
        }
      }
      val field = onNode(hasSetTextAction())
      field.performTextReplacement("lu")
      answer("lu", "Lunava")
      onNodeWithText("Lunava").assertIsDisplayed()
      field.performTextReplacement("mi")
      onNodeWithText("Lunava").assertDoesNotExist()
      field.performTextReplacement("mint")
      answer("mint", "Samplemint")
      onNodeWithText("Samplemint").assertIsDisplayed()
      answer("mi", "Mivana")
      onNodeWithText("Mivana").assertDoesNotExist()
      onNodeWithText("Samplemint").assertIsDisplayed()
    }
  }

  private fun ComposeUiTest.searchLunava() {
    onNode(hasSetTextAction()).performTextReplacement("Lunava")
    waitUntilExactlyOneExists(hasText("Lunava oral solution"), 5000)
  }

  private fun ComposeUiTest.saveLunavaAsNeeded() {
    searchLunava()
    onNodeWithText("Lunava oral solution").performClick()
    onNodeWithText("As needed").performScrollTo().performClick()
    onNodeWithText("Save").performClick()
  }

  private fun modelThatCannotSave(beforeFailing: suspend () -> Unit = {}): AddMedicationViewModel {
    val koin = GlobalContext.get()
    val failingDao = object : MedicationDao by koin.get<MedicationDao>() {
      override suspend fun insert(entity: MedicationEntity): Long {
        beforeFailing()
        error("Disk full")
      }
    }
    val repository =
      MedicationRepository(failingDao, koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get())
    return AddMedicationViewModel(repository, koin.get(), koin.get(), koin.get(), koin.get(), koin.get())
  }

  private companion object {
    const val SAVE_ERROR = "Couldn't save your medication. Try again."
  }
}
