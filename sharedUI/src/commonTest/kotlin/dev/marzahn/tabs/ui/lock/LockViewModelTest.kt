package dev.marzahn.tabs.ui.lock

import androidx.navigation3.runtime.NavKey
import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.lock.KeptAppLock
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.logic.lock.UnlockMeans
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.History
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.RestoreBackup
import dev.marzahn.tabs.ui.navigation.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

private const val TITLE = "Title"

@OptIn(ExperimentalCoroutinesApi::class)
class LockViewModelTest {
  private val owner = AnsweringOwner()
  private val time = TestTimeSource()
  private val backStack = MutableStateFlow<List<NavKey>>(listOf(Home))
  private val reminderRoute = DoseAnswer(LocalDateTime(2026, 1, 5, 8, 0))

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun eachPromptThatClosesWithoutUnlockingSaysWhatHappened() = runLockTest {
    val screen = LockViewModel(startLocked())
    fun messageAfter(answer: PromptAnswer): LockMessage {
      screen.askAgain(TITLE)
      owner.answer(answer)
      return screen.message.value
    }

    assertEquals(LockMessage.Waiting, screen.message.value)
    assertEquals(LockMessage.Waiting, messageAfter(PromptAnswer.Cancelled))
    assertEquals(LockMessage.Failed, messageAfter(PromptAnswer.NotRecognised))
    assertEquals(LockMessage.Waiting, messageAfter(PromptAnswer.Cancelled))
    assertEquals(LockMessage.Failed, messageAfter(PromptAnswer.BiometricGone))
    for (answer in listOf(PromptAnswer.LockedOut, PromptAnswer.Cancelled, PromptAnswer.NotRecognised)) {
      assertEquals(LockMessage.LockedOut, messageAfter(answer))
    }
    assertEquals(LockMessage.Waiting, messageAfter(PromptAnswer.Confirmed))
  }

  @Test
  fun aPhoneWithoutAUsableBiometricIsNeverToldToUseOne() = runLockTest {
    val messages = mapOf(
      UnlockMeans.NoBiometricSetUp to LockMessage.NoBiometricSetUp,
      UnlockMeans.NoUsableBiometric to LockMessage.NoUsableBiometric,
    )
    for ((means, message) in messages) {
      owner.means = means
      val screen = LockViewModel(startLocked())
      assertEquals(message, screen.message.value)

      screen.askAgain(TITLE)
      owner.answer(PromptAnswer.LockedOut)

      assertEquals(message, screen.message.value)
    }
  }

  @Test
  fun tabsAsksByItselfOnEachReturnAndForEachTapOnAReminder() = runLockTest {
    val lock = startLocked()
    val screen = LockViewModel(lock)
    openLockScreen(screen)
    assertEquals(1, owner.asks)
    owner.answer(PromptAnswer.Cancelled)

    lock.wentOffScreen()
    time += 1.seconds
    lock.cameOnScreen()
    assertEquals(2, owner.asks)
    owner.answer(PromptAnswer.Cancelled)

    backStack.value += History
    assertEquals(3, owner.asks)
    owner.answer(PromptAnswer.Confirmed)
    assertFalse(lock.isLocked.value)
  }

  @Test
  fun eachReturnFromUnderTheShadeOpensOnePrompt() = runLockTest {
    val lock = startLocked()
    openLockScreen(LockViewModel(lock))
    owner.answer(PromptAnswer.Cancelled)

    for (asks in 2..3) {
      lock.wentBehind()
      time += 1.seconds
      lock.cameInFront(isInSplitScreen = false)
      assertEquals(asks, owner.asks)

      owner.answer(PromptAnswer.Cancelled)
      assertEquals(asks, owner.asks)
    }
  }

  @Test
  fun tabsGettingTheFocusOnlyAfterItsPromptOpenedAsksNoSecondTime() = runLockTest {
    val lock = startLocked()
    lock.wentBehind()
    openLockScreen(LockViewModel(lock))

    lock.cameInFront(isInSplitScreen = false)
    owner.answer(PromptAnswer.Cancelled)

    assertEquals(1, owner.asks)
  }

  @Test
  fun inSplitScreenOnlyComingOnScreenOpensThePrompt() = runLockTest {
    val lock = startLocked()
    openLockScreen(LockViewModel(lock))
    owner.answer(PromptAnswer.Cancelled)

    lock.wentBehind()
    lock.cameInFront(isInSplitScreen = true)
    assertEquals(1, owner.asks)

    lock.wentOffScreen()
    lock.cameOnScreen()
    assertEquals(2, owner.asks)
  }

  @Test
  fun aRestoreThatEndsBehindAnOpenPromptOpensNoSecondOneWhenThatIsCancelled() = runLockTest {
    backStack.value = listOf(reminderRoute, RestoreBackup)
    val screen = LockViewModel(startLocked())
    val beforeRestore = openLockScreen(screen)

    reopenAfterRestore(beforeRestore, screen, listOf(Home))
    owner.answer(PromptAnswer.Cancelled)
    assertEquals(1, owner.asks)

    screen.askAgain(TITLE)
    assertEquals(2, owner.asks)
  }

  @Test
  fun aRestoreThatEndsAfterThePromptWasCancelledOpensNoneUntilAReminderIsTapped() = runLockTest {
    backStack.value = listOf(Home, Settings, RestoreBackup)
    val screen = LockViewModel(startLocked())
    val beforeRestore = openLockScreen(screen)
    owner.answer(PromptAnswer.Cancelled)

    reopenAfterRestore(beforeRestore, screen, listOf(Home))
    assertEquals(1, owner.asks)

    backStack.value += reminderRoute
    assertEquals(2, owner.asks)
  }

  @Test
  fun aReminderTappedAsARestoreEndsStillOpensThePrompt() = runLockTest {
    backStack.value = listOf(Home, Settings, RestoreBackup)
    val screen = LockViewModel(startLocked())
    val beforeRestore = openLockScreen(screen)
    owner.answer(PromptAnswer.Cancelled)

    reopenAfterRestore(beforeRestore, screen, listOf(Home, reminderRoute))

    assertEquals(2, owner.asks)
  }

  @Test
  fun aScreenThatGoesOffAndOnWithoutStoppingTabsAsksAgainUnlessAPromptIsStillOpen() = runLockTest {
    val lock = startLocked()
    openLockScreen(LockViewModel(lock))

    lock.lock()
    owner.answer(PromptAnswer.Cancelled)
    assertEquals(1, owner.asks)

    lock.lock()
    assertEquals(2, owner.asks)
    owner.answer(PromptAnswer.Confirmed)

    lock.lock()
    assertEquals(3, owner.asks)
  }

  @Test
  fun aPromptThatClosedOutOfSightIsNotSaidOnceTheNextOneIsDue() = runLockTest {
    for (nextPromptOpensFirst in listOf(true, false)) {
      val lock = startLocked()
      val screen = LockViewModel(lock)
      openLockScreen(screen).cancel()
      owner.answer(PromptAnswer.Cancelled)
      lock.wentOffScreen()
      lock.cameOnScreen()

      val said = mutableListOf<LockMessage>()
      if (nextPromptOpensFirst) openLockScreen(screen)
      backgroundScope.launch { screen.closedPrompts.toList(said) }
      if (!nextPromptOpensFirst) openLockScreen(screen)
      assertEquals(emptyList(), said)

      owner.answer(PromptAnswer.NotRecognised)
      assertEquals(listOf(LockMessage.Failed), said)
    }
  }

  @Test
  fun turningThePhoneAsksNoSecondTime() = runLockTest {
    val screen = LockViewModel(startLocked())
    val beforeTurning = openLockScreen(screen)
    owner.answer(PromptAnswer.Cancelled)

    beforeTurning.cancel()
    openLockScreen(screen)

    assertEquals(1, owner.asks)
  }

  @Test
  fun aScreenLockPageLeftUnansweredIsFollowedByAPromptOnlyAfterAMinute() = runLockTest {
    for ((timeOnPage, asks) in listOf(59.seconds to 1, 1.minutes to 2)) {
      owner.asks = 0
      val lock = startLocked()
      openLockScreen(LockViewModel(lock))

      lock.wentOffScreen()
      time += timeOnPage
      lock.cameOnScreen()
      owner.answer(PromptAnswer.Cancelled)

      assertEquals(asks, owner.asks)
      if (asks == 2) owner.answer(PromptAnswer.Cancelled)
    }
  }

  @Test
  fun aSecondTapOnUnlockOpensNoSecondPrompt() = runLockTest {
    val screen = LockViewModel(startLocked())

    repeat(2) { screen.askAgain(TITLE) }
    owner.answer(PromptAnswer.Cancelled)

    assertEquals(1, owner.asks)
  }

  private fun runLockTest(test: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher(), testBody = test)

  private fun TestScope.openLockScreen(screen: LockViewModel) =
    backgroundScope.launch { screen.askWhenDue(backStack, TITLE) }

  private fun TestScope.reopenAfterRestore(beforeRestore: Job, screen: LockViewModel, restoredTo: List<NavKey>) {
    beforeRestore.cancel()
    backStack.value = restoredTo
    openLockScreen(screen)
  }

  private fun startLocked() = BiometricAppLock(TurnedOnStorage, owner, time).apply { cameOnScreen() }

  private object TurnedOnStorage : AppLockStorage {
    override fun read() = KeptAppLock.On

    override suspend fun keep(lock: KeptAppLock) = true
  }

  private class AnsweringOwner : OwnerPrompt {
    var means = UnlockMeans.UsableBiometric
    var asks = 0
    private val answers = Channel<PromptAnswer>()

    fun answer(answer: PromptAnswer) {
      check(answers.trySend(answer).isSuccess) { "No prompt is open" }
    }

    override fun unlockMeans() = means

    override fun isBiometricPossible() = means != UnlockMeans.NoUsableBiometric

    override suspend fun askForBiometric(words: TurnOnWords) = error("Unlocking takes the screen lock too")

    override suspend fun askForBiometricOrScreenLock(title: String): PromptAnswer {
      asks++
      return answers.receive()
    }
  }
}
