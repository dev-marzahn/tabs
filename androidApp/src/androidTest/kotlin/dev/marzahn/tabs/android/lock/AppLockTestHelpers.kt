package dev.marzahn.tabs.android.lock

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import dev.marzahn.tabs.android.APP_UPDATE_TIMEOUT_MILLIS
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.lock.ChangeEnding
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_time_picker_title
import dev.marzahn.tabs.ui.resources.find_as_typed
import dev.marzahn.tabs.ui.resources.schedule_time_label
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.koin.core.context.GlobalContext
import org.koin.core.module.Module
import org.koin.dsl.module

internal fun askingThrough(owner: FakeOwnerPrompt): Module = module { single<OwnerPrompt> { owner } }

internal fun AppLock.turnOnAs(owner: FakeOwnerPrompt) =
  confirmedBy(owner) { turnOn(TurnOnWords("Title", text = "Text", cancel = "Cancel")) }

internal fun AppLock.turnOffAs(owner: FakeOwnerPrompt) = confirmedBy(owner) { turnOff("Title") }

internal fun AppLock.awaitLocked() {
  runBlocking { withTimeout(APP_UPDATE_TIMEOUT_MILLIS) { isLocked.first { it } } }
}

internal fun ComposeTestRule.openFormForExamplin(activity: ActivityScenario<MainActivity>) {
  activity.onActivity { GlobalContext.get().get<TabsNavigator>().navigate(AddMedication) }
  awaitNode(hasSetTextAction()).performTextReplacement("Examplin")
  Espresso.closeSoftKeyboard()
  click(hasText(text(Res.string.find_as_typed, "Examplin")))
  awaitNode(timeField())
}

internal fun ComposeTestRule.openTimePicker() {
  onNode(timeField()).performScrollTo().performClick()
  awaitNode(hasText(text(Res.string.add_medication_time_picker_title)))
}

private fun timeField() = hasContentDescription(text(Res.string.schedule_time_label))

private fun confirmedBy(owner: FakeOwnerPrompt, change: suspend () -> ChangeEnding) {
  owner.answer(PromptAnswer.Confirmed)
  assertEquals(PromptAnswer.Confirmed, runBlocking { withTimeout(APP_UPDATE_TIMEOUT_MILLIS) { change() } })
}
