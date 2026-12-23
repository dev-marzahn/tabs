package dev.marzahn.tabs.android.lock

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.APP_UPDATE_TIMEOUT_MILLIS
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.reminders.ReminderIntents
import dev.marzahn.tabs.android.reminders.launchTabsWithIntentMatchingAReminderTap
import dev.marzahn.tabs.android.runShellCommand
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.KeptAppLock
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.UnlockMeans
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_save
import dev.marzahn.tabs.ui.resources.add_medication_time_picker_title
import dev.marzahn.tabs.ui.resources.dose_answer_go_to_today
import dev.marzahn.tabs.ui.resources.find_as_typed
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.lock_title
import dev.marzahn.tabs.ui.resources.lock_turned_off_ok
import dev.marzahn.tabs.ui.resources.lock_turned_off_title
import dev.marzahn.tabs.ui.resources.schedule_time_label
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource
import kotlin.time.TimeSource

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LockScreenInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val owner = FakeOwnerPrompt()
  private val time = TestTimeSource()
  private val koin = GlobalContext.get().apply {
    loadModules(
      listOf(
        module {
          single<OwnerPrompt> { owner }
          single<TimeSource> { time }
        },
      ),
    )
  }
  private val settingsButton = hasContentDescription(text(Res.string.home_action_settings))
  private val lockTitle = hasText(text(Res.string.lock_title))
  private val turnedOffTitle = hasText(text(Res.string.lock_turned_off_title))
  private val name = hasText("Examplin")
  private val timeField = hasContentDescription(text(Res.string.schedule_time_label))

  @Before
  fun turnLockOn() {
    koin.get<FirstRunStorage>().markCompleted()
    assertTrue(runBlocking { koin.get<AppLockStorage>().keep(KeptAppLock.On) })
  }

  @Test
  fun aPickerOverAHalfFilledFormIsGoneWhileTabsIsLockedAndThereAgainAfterwards() {
    openTabs { activity ->
      unlock()
      val picker = hasText(text(Res.string.add_medication_time_picker_title))
      openFormForExamplin(activity)
      compose.onNode(timeField).performScrollTo().performClick()
      compose.awaitNode(picker)

      lockByLeavingForAMinute(activity)
      compose.onNode(picker).assertDoesNotExist()
      compose.onNode(name).assertDoesNotExist()

      unlock()
      compose.awaitNode(picker)
      compose.awaitNode(name)
    }
  }

  @Test
  fun aFormLockedWithItsKeyboardOpenHasItsSaveButtonAtTheBottomAgainAfterwards() {
    runShellCommand("settings put secure show_ime_with_hard_keyboard 1")
    openTabs { activity ->
      unlock()
      openFormForExamplin(activity)
      val save = hasText(text(Res.string.add_medication_save)) and hasClickAction()
      fun bottomOfSave() = compose.onNode(save).fetchSemanticsNode().boundsInRoot.bottom
      val bottomWithoutKeyboard = bottomOfSave()
      compose.onNode(name).performClick()
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { bottomOfSave() < bottomWithoutKeyboard }

      lockByTurningTheScreenOff()
      unlock()

      compose.awaitNode(save)
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { bottomOfSave() == bottomWithoutKeyboard }
    }
  }

  @Test
  fun aReminderTappedWhileTabsIsOpenAndLockedAsksAgainAndLandsOnItsDoses() {
    launchTabsWithIntentMatchingAReminderTap().use {
      compose.awaitNode(lockTitle)
      owner.answer(PromptAnswer.Cancelled)

      val goToToday = hasText(text(Res.string.dose_answer_go_to_today))
      val context = ApplicationProvider.getApplicationContext<Context>()
      ReminderIntents.openDoseAnswerPendingIntent(context, LocalDateTime(2026, 12, 14, 8, 0)).send()
      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { owner.asks.value.size == 2 }
      compose.onNode(goToToday).assertDoesNotExist()

      unlock()
      compose.awaitNode(goToToday)
    }
  }

  @Test
  fun backLeavesTabsLockedWithoutClosingIt() {
    openTabs { activity ->
      compose.awaitNode(lockTitle)
      owner.answer(PromptAnswer.Cancelled)
      compose.waitForIdle()

      Espresso.pressBackUnconditionally()

      compose.waitUntil(APP_UPDATE_TIMEOUT_MILLIS) { activity.state == Lifecycle.State.CREATED }
      assertTrue(koin.get<AppLock>().isLocked.value)
    }
  }

  @Test
  fun withNoScreenLockLeftTheUserIsToldUntilTheyCloseTheDialog() {
    owner.means = UnlockMeans.NoScreenLock
    openTabs { activity ->
      compose.awaitNode(turnedOffTitle)
      compose.awaitNode(settingsButton)
      activity.recreate()
      compose.awaitNode(turnedOffTitle)

      compose.click(hasText(text(Res.string.lock_turned_off_ok)))
      compose.waitUntilDoesNotExist(turnedOffTitle, APP_UPDATE_TIMEOUT_MILLIS)
      assertEquals(KeptAppLock.Off, koin.get<AppLockStorage>().read())
      assertFalse(koin.get<AppLock>().isOn.value)
    }
  }

  private fun openTabs(test: (ActivityScenario<MainActivity>) -> Unit) =
    ActivityScenario.launch(MainActivity::class.java).use(test)

  private fun openFormForExamplin(activity: ActivityScenario<MainActivity>) {
    activity.onActivity { koin.get<TabsNavigator>().navigate(AddMedication) }
    compose.awaitNode(hasSetTextAction()).performTextReplacement("Examplin")
    Espresso.closeSoftKeyboard()
    compose.click(hasText(text(Res.string.find_as_typed, "Examplin")))
    compose.awaitNode(timeField)
  }

  private fun lockByLeavingForAMinute(activity: ActivityScenario<MainActivity>) {
    activity.moveToState(Lifecycle.State.CREATED)
    time += 1.minutes
    activity.moveToState(Lifecycle.State.RESUMED)
    compose.awaitNode(lockTitle)
  }

  private fun lockByTurningTheScreenOff() {
    runShellCommand("input keyevent KEYCODE_SLEEP")
    runBlocking { koin.get<AppLock>().isLocked.first { it } }
    runShellCommand("input keyevent KEYCODE_WAKEUP")
    runShellCommand("wm dismiss-keyguard")
    compose.awaitNode(lockTitle)
  }

  private fun unlock() {
    owner.answer(PromptAnswer.Confirmed)
    compose.waitUntilDoesNotExist(lockTitle, APP_UPDATE_TIMEOUT_MILLIS)
  }
}
