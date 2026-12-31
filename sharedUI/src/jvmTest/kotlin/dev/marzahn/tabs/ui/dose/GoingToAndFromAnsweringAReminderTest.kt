package dev.marzahn.tabs.ui.dose

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.Lifecycle
import dev.marzahn.tabs.ui.home.homeTestHarness
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val SNOOZE_FAILED_TITLE = "Couldn't snooze"

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class GoingToAndFromAnsweringAReminderTest {
  private val harness = homeTestHarness(TestScope(), instantOnReminderDay(LocalTime(8, 12)), TimeZone.UTC)
  private val screens = ScreensAroundAReminder(harness)
  private val tenPastEight = reminderAt(LocalTime(8, 10))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() {
    harness.viewModelStore.clear()
    Dispatchers.resetMain()
  }

  @Test
  fun aSnoozeGoesToTodayWhichSaysWhenTheReminderComesBack() = runComposeUiTest {
    openReminderAtEight(screens)

    onNodeWithText("Snooze").performClick()
    advanceToTheEnd()

    onNodeWithText("Today").assertIsDisplayed()
    onNodeWithText("Reminder snoozed. It comes back at 08:42.").assertIsDisplayed()
  }

  @Test
  fun aFailureWhileTheScreenIsStillLeavingIsSaidOnToday() = runComposeUiTest {
    openReminderAtEight(screens)
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    onNodeWithContentDescription("Back").performClick()
    advance(MID_CHANGE_MILLIS)
    onNodeWithText("Snooze").assertExists()
    failing.complete()
    advanceToTheEnd()

    onNodeWithText("Snooze").assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aFailuresDialogWaitsForTodayWhileTheScreenIsStillLeaving() = runComposeUiTest {
    screens.addDaily("Demoxil", LocalTime(8, 0), LocalTime(8, 10))
    openReminderAtEight(screens)
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    onNodeWithContentDescription("Back").performClick()
    advance(MID_CHANGE_MILLIS)
    failing.complete()
    advance(MID_CHANGE_MILLIS)
    onNodeWithText("Snooze").assertExists()
    onNodeWithText(SNOOZE_FAILED_TITLE).assertDoesNotExist()

    advanceToTheEnd()
    onNodeWithText("Snooze").assertDoesNotExist()
    onNodeWithText(SNOOZE_FAILED_TITLE).assertIsDisplayed()
  }

  @Test
  fun aFailureUnderAnotherRemindersScreenIsSaidOnTodayAndNotThere() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    openReminderAtEight(screens)
    val failing = startFailingSnooze(harness.snooze.reminderSnooze)

    screens.navigator.navigate(tenPastEight)
    advanceToTheEnd()
    failing.complete()
    advanceToTheEnd()
    onNodeWithText("Due at 08:10").assertIsDisplayed()
    onNodeWithText(SNOOZE_FAILED).assertDoesNotExist()

    onNodeWithContentDescription("Back").performClick()
    advanceToTheEnd()
    onNodeWithText(SNOOZE_FAILED).assertIsDisplayed()
  }

  @Test
  fun aSnoozeThatEndsUnderAnotherRemindersScreenLeavesItInFront() = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    openReminderAtEight(screens)
    val snoozing = startSnooze(harness.snooze.reminderSnooze)

    screens.navigator.navigate(tenPastEight)
    advance(MID_CHANGE_MILLIS)
    onNodeWithText("Due at 08:00").assertExists()
    snoozing.complete()
    advanceToTheEnd()

    onNodeWithText("Due at 08:10").assertIsDisplayed()
  }

  @Test
  fun snoozeIsCheckedAgainEachTimeTheAppComesToTheFront() = runComposeUiTest {
    openReminderAtEight(screens, missedAt = LocalTime(9, 0))
    onNodeWithText("Snooze").assertExists()

    screens.phone.moveTo(Lifecycle.State.STARTED)
    harness.clock.now = instantOnReminderDay(LocalTime(8, 31))
    screens.phone.moveTo(Lifecycle.State.RESUMED)
    advanceToTheEnd()

    onNodeWithText("Take all").assertExists()
    onNodeWithText("Snooze").assertDoesNotExist()
  }

  @Test
  fun theDosesAreThereWhileTheScreenIsStillOpening() = runComposeUiTest {
    screens.addDaily("Examplin", LocalTime(8, 0))
    showToday(screens)

    screens.navigator.navigate(reminderAt(LocalTime(8, 0)))
    advance(MID_CHANGE_MILLIS)

    onNodeWithText("Today").assertExists()
    onNodeWithText("Examplin 10 mg").assertExists()
  }
}
