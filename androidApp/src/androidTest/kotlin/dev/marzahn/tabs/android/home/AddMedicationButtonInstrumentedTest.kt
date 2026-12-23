package dev.marzahn.tabs.android.home

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_add_medication
import dev.marzahn.tabs.ui.resources.home_log_another_title
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class AddMedicationButtonInstrumentedTest {

  @get:Rule
  val compose = createEmptyComposeRule()

  private val medicationRepository = GlobalContext.get().get<MedicationRepository>()
  private val seededIds = mutableListOf<Long>()

  @Before
  fun setUp() = runBlocking {
    GlobalContext.get().get<FirstRunStorage>().markCompleted()
    repeat(ENOUGH_ROWS_TO_SCROLL) { index ->
      seededIds += medicationRepository.add(asNeeded("Samplex ${index + 1}")).id
    }
  }

  @After
  fun tearDown() = runBlocking {
    seededIds.forEach { medicationRepository.delete(it) }
  }

  @Test
  fun theButtonIsNamedOnceWithItsTextShownAndShrunkToItsIcon() {
    ActivityScenario.launch(MainActivity::class.java).use {
      val widthWithText = widthOfButtonNamedOnce()

      compose.awaitNode(hasScrollToNodeAction())
        .performScrollToNode(hasText(text(Res.string.home_log_another_title)))

      val widthOfIconOnly = widthOfButtonNamedOnce()
      assertTrue(
        "Expected the button to shrink from $widthWithText px, but it is $widthOfIconOnly px wide",
        widthOfIconOnly < widthWithText,
      )
    }
  }

  private fun widthOfButtonNamedOnce(): Int {
    val name = text(Res.string.home_add_medication)
    return compose.awaitNode(hasClickAction() and hasContentDescription(name))
      .assertContentDescriptionEquals(name)
      .assert(!hasText(name))
      .fetchSemanticsNode()
      .size
      .width
  }

  private fun asNeeded(name: String) = Medication(
    name = name,
    strength = "200 mg",
    form = MedicationForm.Tablet,
    unit = "tablet",
    isAsNeeded = true,
  )

  private companion object {
    const val ENOUGH_ROWS_TO_SCROLL = 20
  }
}
