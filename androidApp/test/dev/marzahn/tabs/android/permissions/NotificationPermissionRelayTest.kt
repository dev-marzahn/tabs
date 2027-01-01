package dev.marzahn.tabs.android.permissions

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.marzahn.tabs.android.TestLifecycleOwner
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationPermissionRelayTest {
  private val relay = NotificationPermissionRelay()
  private val askedOn = mutableListOf<String>()

  private inner class Screen(name: String, private val viewModels: ViewModelStore = ViewModelStore()) {
    private val owner = TestLifecycleOwner()
    private val question = ViewModelProvider.create(
      viewModels,
      viewModelFactory { initializer { NotificationQuestion() } },
    )[NotificationQuestion::class]

    init {
      relay.bindTo(owner.lifecycle) { question.ask { askedOn += name } }
    }

    fun moveTo(state: Lifecycle.State) = owner.moveTo(state)

    fun answer(granted: Boolean) = question.answer(granted)

    fun recreated(name: String) = Screen(name, viewModels)

    fun close() {
      moveTo(Lifecycle.State.DESTROYED)
      viewModels.clear()
    }
  }

  private fun TestScope.ask() = async(start = CoroutineStart.UNDISPATCHED) { relay.ask() }

  @Test
  fun twoScreensAskingAtOnceEachHearTheirOwnAnswer() = runTest {
    val first = Screen("first").apply { moveTo(Lifecycle.State.RESUMED) }
    val firstAnswer = ask()
    val second = Screen("second").apply { moveTo(Lifecycle.State.RESUMED) }
    val secondAnswer = ask()

    second.answer(false)
    first.answer(true)

    assertEquals(listOf("first", "second"), askedOn)
    assertEquals(true, firstAnswer.await())
    assertEquals(false, secondAnswer.await())
  }

  @Test
  fun aSecondTapWhileTheQuestionIsOpenSharesItsAnswer() = runTest {
    val screen = Screen("only").apply { moveTo(Lifecycle.State.RESUMED) }
    val taps = listOf(ask(), ask())

    screen.answer(true)

    assertEquals(listOf("only"), askedOn)
    assertEquals(listOf<Boolean?>(true, true), taps.map { it.await() })
  }

  @Test
  fun anAnswerNobodyWaitedForIsNotTheNextQuestionsAnswer() = runTest {
    val screen = Screen("only").apply { moveTo(Lifecycle.State.RESUMED) }
    screen.answer(false)

    val answer = ask()
    screen.answer(true)

    assertEquals(listOf("only"), askedOn)
    assertEquals(true, answer.await())
  }

  @Test
  fun aQuestionOpenWhileItsScreenTurnsIsAnsweredOnTheNewScreen() = runTest {
    val old = Screen("old").apply { moveTo(Lifecycle.State.RESUMED) }
    val answer = ask()
    val recreated = old.recreated("recreated")
    old.moveTo(Lifecycle.State.DESTROYED)
    recreated.moveTo(Lifecycle.State.CREATED)

    recreated.answer(true)

    assertEquals(true, answer.await())
  }

  @Test
  fun aQuestionWhoseScreenClosesEndsWithoutAnAnswer() = runTest {
    val screen = Screen("only").apply { moveTo(Lifecycle.State.RESUMED) }
    val answer = ask()

    screen.close()
    runCurrent()

    assertTrue(answer.isCancelled)
  }

  @Test
  fun theFirstScreenAsksAgainOnceASecondOneOverItCloses() = runTest {
    val first = Screen("first")
    first.moveTo(Lifecycle.State.RESUMED)
    first.moveTo(Lifecycle.State.CREATED)
    val second = Screen("second")
    second.moveTo(Lifecycle.State.RESUMED)

    first.moveTo(Lifecycle.State.RESUMED)
    second.moveTo(Lifecycle.State.DESTROYED)
    val answer = ask()
    first.answer(true)

    assertEquals(listOf("first"), askedOn)
    assertEquals(true, answer.await())
  }

  @Test
  fun aRecreatedScreenAsksUntilItCloses() = runTest {
    val old = Screen("old")
    old.moveTo(Lifecycle.State.RESUMED)
    old.moveTo(Lifecycle.State.CREATED)
    val recreated = old.recreated("recreated")
    recreated.moveTo(Lifecycle.State.RESUMED)
    old.moveTo(Lifecycle.State.DESTROYED)

    val answer = ask()
    recreated.answer(true)
    assertEquals(listOf("recreated"), askedOn)
    assertEquals(true, answer.await())

    recreated.moveTo(Lifecycle.State.DESTROYED)
    assertNull(relay.ask())
  }

  @Test
  fun withNoScreenThereIsNoAnswer() = runTest {
    assertNull(relay.ask())
  }
}
