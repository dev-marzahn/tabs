package dev.marzahn.tabs.android.medications

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_time_picker_title
import dev.marzahn.tabs.ui.resources.find_as_typed
import dev.marzahn.tabs.ui.resources.schedule_time_label
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext

internal fun ComposeTestRule.openFormForExamplin(activity: ActivityScenario<MainActivity>) {
  activity.onActivity { GlobalContext.get().get<TabsNavigator>().navigate(AddMedication) }
  awaitNode(hasSetTextAction()).performTextReplacement("Examplin")
  Espresso.closeSoftKeyboard()
  click(hasText(text(Res.string.find_as_typed, "Examplin")))
  awaitNode(timeField())
}

internal fun openStoredExamplin(
  activity: ActivityScenario<MainActivity>,
  routeFor: (medicationId: Long) -> TabsRoute = ::EditMedication,
) {
  val koin = GlobalContext.get()
  val examplin = Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true)
  val stored = runBlocking { koin.get<MedicationRepository>().add(examplin) }
  activity.onActivity { koin.get<TabsNavigator>().navigate(routeFor(stored.id)) }
}

internal fun ComposeTestRule.openTimePicker() {
  onNode(timeField()).performScrollTo().performClick()
  awaitNode(hasText(text(Res.string.add_medication_time_picker_title)))
}

internal fun timeField() = hasText(text(Res.string.schedule_time_label)) and hasClickAction()
