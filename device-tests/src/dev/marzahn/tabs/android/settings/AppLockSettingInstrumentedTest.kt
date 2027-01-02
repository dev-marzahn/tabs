package dev.marzahn.tabs.android.settings

import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.awaitSnackbarToPass
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.lock.FakeOwnerPrompt
import dev.marzahn.tabs.android.lock.askingThrough
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.UnlockMeans
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.settings_lock
import dev.marzahn.tabs.ui.resources.settings_lock_off_body
import dev.marzahn.tabs.ui.resources.settings_lock_off_none_set_up_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_none_set_up_body
import dev.marzahn.tabs.ui.resources.settings_lock_still_on
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class AppLockSettingInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val owner = FakeOwnerPrompt()
  private val koin = GlobalContext.get().apply { loadModules(listOf(askingThrough(owner))) }

  @Before
  fun setUp() = koin.get<FirstRunStorage>().markCompleted()

  @Test
  fun withNoMedicationTheRowFollowsWhatThePhoneHasAndWhatThePromptSays() {
    val off = switchRow(Res.string.settings_lock, Res.string.settings_lock_off_body) and isOff() and isEnabled()
    val on = switchRow(Res.string.settings_lock, Res.string.settings_lock_on_body) and isOn() and isEnabled()
    val offWithNoneSetUp =
      switchRow(Res.string.settings_lock, Res.string.settings_lock_off_none_set_up_body) and isOff() and isNotEnabled()
    val onWithNoneSetUp =
      switchRow(Res.string.settings_lock, Res.string.settings_lock_on_none_set_up_body) and isOn() and isEnabled()

    owner.means = UnlockMeans.NoBiometricSetUp
    ActivityScenario.launch(MainActivity::class.java).use { tabs ->
      compose.openSettings()
      compose.awaitNode(offWithNoneSetUp)

      tabs.comeBackWith(UnlockMeans.UsableBiometric)
      owner.answer(PromptAnswer.Confirmed)
      compose.click(off)
      compose.awaitNode(on)

      owner.answer(PromptAnswer.NotRecognised)
      compose.click(on)
      compose.awaitSnackbarToPass(text(Res.string.settings_lock_still_on))
      compose.awaitNode(on)

      tabs.comeBackWith(UnlockMeans.NoBiometricSetUp)
      owner.answer(PromptAnswer.Confirmed)
      compose.click(onWithNoneSetUp)
      compose.awaitNode(offWithNoneSetUp)
    }
  }

  private fun ActivityScenario<MainActivity>.comeBackWith(means: UnlockMeans) {
    moveToState(Lifecycle.State.CREATED)
    owner.means = means
    moveToState(Lifecycle.State.RESUMED)
  }
}
