package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.ui.home.HomeTestHarness
import dev.marzahn.tabs.ui.home.homeTestHarness
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.koin.core.module.Module

@OptIn(ExperimentalTestApi::class)
internal class TwoDosesToAnswer(today: (HomeTestHarness) -> Module = ::todayWithSnoozeResults) {
  val harness = homeTestHarness(TestScope(), instantOnReminderDay(LocalTime(8, 12)), TimeZone.UTC)
  val screens = ScreensAroundAReminder(harness, today(harness))
  val eightOClock = reminderAt(LocalTime(8, 0))
  val tenPastEight = reminderAt(LocalTime(8, 10))

  suspend fun savedAnswers(): List<Intake> = harness.intakes.getAll()

  context(ui: ComposeUiTest)
  suspend fun openAtEight() {
    screens.addDaily("Demoxil", LocalTime(8, 0))
    ui.openReminderAtEight(screens)
  }

  context(ui: ComposeUiTest)
  suspend fun openOverAnotherReminder() {
    listOf("Demoxil", "Placebrin").forEach { screens.addDaily(it, LocalTime(8, 10)) }
    ui.openReminderAtEight(screens)
    screens.navigator.navigate(tenPastEight)
    ui.advanceToTheEnd()
  }

  context(ui: ComposeUiTest)
  fun takeBothHeldUp(): List<CompletableDeferred<Unit>> {
    val saves = harness.holdUpSaves(2)
    repeat(2) { ui.onAllNodesWithText("Take")[it].performClick() }
    ui.advanceToTheEnd()
    return saves
  }

  context(ui: ComposeUiTest)
  suspend fun showAllAnsweredWhileTheFirstIsChangedToSkipped(): CompletableDeferred<Unit> {
    openAtEight()
    ui.onAllNodesWithText("Take")[0].performClick()
    ui.advanceToTheEnd()
    ui.onNodeWithText("Taken 08:12").performClick()
    ui.advanceToTheEnd()

    val (answering, changing) = harness.holdUpSaves(2)
    ui.onAllNodesWithText("Take")[1].performClick()
    ui.onAllNodesWithText("Skip")[0].performClick()
    answering.complete(Unit)
    ui.advanceToTheEnd()
    ui.onNodeWithText("All answered").assertIsDisplayed()
    return changing
  }

  context(ui: ComposeUiTest)
  fun leaveBy(way: WayToToday) {
    when (way) {
      WayToToday.TopBar -> ui.onNodeWithContentDescription("Back").performClick()
      WayToToday.Android -> screens.backSwipe.finish()
      WayToToday.GoToToday -> ui.onNodeWithText("Go to Today").performClick()
    }
    ui.advanceToTheEnd()
  }
}

internal enum class WayToToday { TopBar, Android, GoToToday }
