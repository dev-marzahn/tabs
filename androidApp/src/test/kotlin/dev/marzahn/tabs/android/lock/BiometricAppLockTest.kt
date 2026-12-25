package dev.marzahn.tabs.android.lock

import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.lock.ChangeEnding
import dev.marzahn.tabs.logic.lock.KeptAppLock
import dev.marzahn.tabs.logic.lock.PromptAnswer
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.logic.lock.UnlockEnding
import dev.marzahn.tabs.logic.lock.UnlockMeans
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

private const val TITLE = "Title"
private val turnOnWords = TurnOnWords(TITLE, text = "Text", cancel = "Cancel")

class BiometricAppLockTest {
  private val owner = FakeOwnerPrompt()
  private val storage = InMemoryStorage()
  private val time = TestTimeSource()

  @Test
  fun theLockIsOffUntilTheBiometricTurnsItOnAndTabsThenStartsLocked() = runBlocking {
    val lock = startTabs()
    assertFalse(lock.isOn.value)
    assertFalse(lock.isLocked.value)

    owner.answer(PromptAnswer.Confirmed)
    assertEquals(PromptAnswer.Confirmed, lock.turnOn(turnOnWords))

    assertEquals(listOf(Ask.Biometric), owner.asks.value)
    assertTrue(lock.isOn.value)
    assertFalse(lock.isLocked.value)
    assertTrue(startTabs().isLocked.value)
  }

  @Test
  fun aPromptThatWasNotConfirmedLeavesTheLockAsItWasAndSaysWhy() = runBlocking {
    for (answer in PromptAnswer.entries - PromptAnswer.Confirmed) {
      storage.kept = KeptAppLock.Off
      val offLock = startTabs()
      owner.answer(answer)
      assertEquals(answer, offLock.turnOn(turnOnWords))
      assertFalse(offLock.isOn.value)
      assertEquals(KeptAppLock.Off, storage.kept)

      val onLock = startTabsUnlocked()
      owner.answer(answer)
      assertEquals(answer, onLock.turnOff(TITLE))
      assertTrue(onLock.isOn.value)
      assertEquals(KeptAppLock.On, storage.kept)
    }
  }

  @Test
  fun theLockCannotBeTurnedOnWithoutAUsableBiometric() = runBlocking {
    for (means in UnlockMeans.entries - UnlockMeans.UsableBiometric) {
      owner.means = means
      assertEquals(PromptAnswer.BiometricGone, startTabs().turnOn(turnOnWords))
    }
    assertEquals(emptyList(), owner.asks.value)
  }

  @Test
  fun aChoiceThatCannotBeKeptStaysAsItWas() = runBlocking {
    for (kept in listOf(KeptAppLock.Off, KeptAppLock.On)) {
      storage.kept = kept
      storage.isFull = true
      val lock = startTabs()
      owner.answer(PromptAnswer.Confirmed)

      val ending = if (kept == KeptAppLock.On) lock.turnOff(TITLE) else lock.turnOn(turnOnWords)

      assertEquals(ChangeEnding.NotKept, ending)
      assertEquals(kept == KeptAppLock.On, lock.isOn.value)
    }
  }

  @Test
  fun turningOffTakesTheScreenLockTooAndLastsUntilTheNextStart() = runBlocking {
    val lock = startTabsUnlocked()

    owner.answer(PromptAnswer.Confirmed)
    assertEquals(PromptAnswer.Confirmed, lock.turnOff(TITLE))

    assertEquals(Ask.BiometricOrScreenLock, owner.asks.value.last())
    assertFalse(startTabs().isOn.value)
  }

  @Test
  fun tabsLocksOnComingBackAfterAMinuteAndNotBefore() = runBlocking {
    val lock = startTabsUnlocked()

    lock.leaveFor(59.seconds)
    lock.leaveFor(59.seconds)
    assertFalse(lock.isLocked.value)

    lock.leaveFor(1.minutes)
    assertTrue(lock.isLocked.value)
  }

  @Test
  fun theMinuteStartsWhenSomethingCoversTabsAndRunsOnWhenTabsThenLeavesTheScreen() = runBlocking {
    val lock = startTabsUnlocked()

    lock.beBehindFor(59.seconds)
    lock.beBehindFor(59.seconds)
    assertFalse(lock.isLocked.value)

    lock.beBehindFor(1.minutes)
    assertTrue(lock.isLocked.value)

    owner.answer(PromptAnswer.Confirmed)
    lock.unlock(TITLE)
    lock.wentBehind()
    time += 30.seconds
    lock.leaveFor(30.seconds)
    assertTrue(lock.isLocked.value)
  }

  @Test
  fun aMinuteBehindSomethingElseLocksTabsAlsoWhenItComesBackInSplitScreen() = runBlocking {
    val lock = startTabsUnlocked()

    lock.beBehindFor(1.minutes, isInSplitScreen = true)

    assertTrue(lock.isLocked.value)
    assertTrue(lock.isAskDue.value)
  }

  @Test
  fun comingOnScreenUnderSomethingElseDoesNotStopTheMinute() = runBlocking {
    val lock = startTabsUnlocked()

    lock.wentBehind()
    lock.leaveFor(30.seconds)
    time += 30.seconds
    assertFalse(lock.isLocked.value)

    lock.cameInFront(isInSplitScreen = false)
    assertTrue(lock.isLocked.value)
  }

  @Test
  fun turningThePhoneUnderSomethingElseOpensNoSecondPrompt() = runBlocking {
    storage.kept = KeptAppLock.On
    val lock = startTabs()
    owner.answer(PromptAnswer.Cancelled)
    lock.unlock(TITLE)

    lock.wentBehind()
    lock.cameOnScreen()
    assertFalse(lock.isAskDue.value)

    time += 1.minutes
    lock.cameOnScreen()
    assertFalse(lock.isAskDue.value)
  }

  @Test
  fun turningThePhoneAfterAMinuteUnderSomethingElseLeavesTheAskToComingBackInFront() = runBlocking {
    val lock = startTabsUnlocked()

    lock.wentBehind()
    time += 1.minutes
    lock.cameOnScreen()
    assertFalse(lock.isLocked.value)

    lock.cameInFront(isInSplitScreen = false)
    assertTrue(lock.isLocked.value)
    assertTrue(lock.isAskDue.value)
  }

  @Test
  fun tabsNeverLocksWhileTheLockIsOff() {
    val lock = startTabs()

    lock.leaveFor(5.minutes)
    lock.beBehindFor(5.minutes)
    lock.lock()

    assertFalse(lock.isLocked.value)
  }

  @Test
  fun aScreenLockPageAnsweredAfterMoreThanAMinuteLeavesTabsOpen() = runBlocking {
    for (isAnsweredBeforeTabsIsBack in listOf(true, false)) {
      val lock = startTabsUnlocked()
      lock.lock()
      val ending = async(start = CoroutineStart.UNDISPATCHED) { lock.unlock(TITLE) }
      lock.wentOffScreen()
      time += 2.minutes

      if (!isAnsweredBeforeTabsIsBack) lock.cameOnScreen()
      owner.answer(PromptAnswer.Confirmed)
      assertEquals(PromptAnswer.Confirmed, ending.await())
      if (isAnsweredBeforeTabsIsBack) lock.cameOnScreen()

      assertFalse(lock.isLocked.value)
    }
  }

  @Test
  fun aScreenLockPageLeftUnansweredForAMinuteLocksTabsAndKeepsTheChoice() = runBlocking {
    val lock = startTabsUnlocked()
    val ending = async(start = CoroutineStart.UNDISPATCHED) { lock.turnOff(TITLE) }

    lock.leaveFor(1.minutes)
    owner.answer(PromptAnswer.Cancelled)

    assertEquals(PromptAnswer.Cancelled, ending.await())
    assertTrue(lock.isLocked.value)
    assertEquals(KeptAppLock.On, storage.kept)
  }

  @Test
  fun turningOffIsCancelledByComingBackFromTheScreenLockPageHoweverThePromptBeforeItFailed() = runBlocking {
    for (timeOnThePage in listOf(59.seconds, 1.minutes)) {
      for (failure in listOf(PromptAnswer.LockedOut, PromptAnswer.BiometricGone)) {
        val lock = startTabsUnlocked()
        val ending = async(start = CoroutineStart.UNDISPATCHED) { lock.turnOff(TITLE) }

        lock.leaveFor(timeOnThePage)
        owner.answer(failure)

        assertEquals(PromptAnswer.Cancelled, ending.await())
        assertTrue(lock.isOn.value)
      }
    }
  }

  @Test
  fun aSecondRequestToUnlockShowsNoSecondPromptOnceTabsIsOpen() = runBlocking {
    storage.kept = KeptAppLock.On
    val lock = startTabs()
    val requests = List(2) { async(start = CoroutineStart.UNDISPATCHED) { lock.unlock(TITLE) } }

    owner.answer(PromptAnswer.Confirmed)

    assertEquals(List(2) { PromptAnswer.Confirmed }, requests.map { it.await() })
    assertEquals(1, owner.asks.value.size)
  }

  @Test
  fun withNoScreenLockLeftTabsOpensAndTheUserIsStillToBeToldAfterAStop() = runBlocking {
    storage.kept = KeptAppLock.On
    owner.means = UnlockMeans.NoScreenLock
    val lock = startTabs()

    assertEquals(UnlockEnding.LockTurnedItselfOff, lock.unlock(TITLE))
    assertFalse(lock.isLocked.value)
    assertFalse(lock.isOn.value)
    assertTrue(lock.isTurnedOffNoticeDue.value)

    val nextStart = startTabs()
    assertFalse(nextStart.isLocked.value)
    assertTrue(nextStart.isTurnedOffNoticeDue.value)
    nextStart.turnedOffNoticeSeen()

    assertFalse(nextStart.isTurnedOffNoticeDue.value)
    assertFalse(startTabs().isTurnedOffNoticeDue.value)
  }

  @Test
  fun withNoScreenLockLeftTabsOpensEvenWhenThatCannotBeKept() = runBlocking {
    storage.kept = KeptAppLock.On
    storage.isFull = true
    owner.means = UnlockMeans.NoScreenLock

    repeat(2) {
      val lock = startTabs()
      assertEquals(UnlockEnding.LockTurnedItselfOff, lock.unlock(TITLE))
      assertFalse(lock.isLocked.value)
    }
  }

  @Test
  fun theUserWhoTurnsTheLockOffWithNoScreenLockLeftIsNotToldItTurnedItselfOff() = runBlocking {
    val lock = startTabsUnlocked()
    owner.means = UnlockMeans.NoScreenLock

    assertEquals(PromptAnswer.Confirmed, lock.turnOff(TITLE))

    assertFalse(lock.isOn.value)
    assertFalse(lock.isTurnedOffNoticeDue.value)
  }

  @Test
  fun whatThePhoneHasToUnlockWithIsReadAgainOnComingBack() {
    owner.means = UnlockMeans.NoBiometricSetUp
    val lock = startTabs()
    owner.means = UnlockMeans.UsableBiometric

    lock.leaveFor(5.seconds)

    assertEquals(UnlockMeans.UsableBiometric, lock.unlockMeans.value)
  }

  private fun startTabs() = BiometricAppLock(storage, owner, time).apply { cameOnScreen() }

  private suspend fun startTabsUnlocked(): BiometricAppLock {
    storage.kept = KeptAppLock.On
    owner.answer(PromptAnswer.Confirmed)
    return startTabs().apply { unlock(TITLE) }
  }

  private fun BiometricAppLock.leaveFor(duration: Duration) {
    wentOffScreen()
    time += duration
    cameOnScreen()
  }

  private fun BiometricAppLock.beBehindFor(duration: Duration, isInSplitScreen: Boolean = false) {
    wentBehind()
    time += duration
    cameInFront(isInSplitScreen)
  }

  private class InMemoryStorage : AppLockStorage {
    var kept = KeptAppLock.Off
    var isFull = false

    override fun read() = kept

    override suspend fun keep(lock: KeptAppLock): Boolean {
      if (!isFull) kept = lock
      return !isFull
    }
  }
}
