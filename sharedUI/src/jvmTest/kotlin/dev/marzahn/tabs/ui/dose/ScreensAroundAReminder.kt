package dev.marzahn.tabs.ui.dose

import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.common.SnackbarLayers
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.home.HomeTestHarness
import dev.marzahn.tabs.ui.navigation.BackSwipe
import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.ScreensOf
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.snooze.SnoozeNoticeEffect
import dev.marzahn.tabs.ui.test.FakeReminderSnooze
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.Job
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
internal suspend fun ComposeUiTest.openReminderAtEight(
  screens: ScreensAroundAReminder,
  missedAt: LocalTime = LocalTime(20, 0),
) {
  screens.addDaily("Examplin", LocalTime(8, 0), missedAt)
  showToday(screens)
  screens.navigator.navigate(reminderAt(LocalTime(8, 0)))
  advanceToTheEnd()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.showToday(screens: ScreensAroundAReminder) {
  mainClock.autoAdvance = false
  setContent { screens.Content() }
  advanceToTheEnd()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.startFailingSnooze(reminderSnooze: FakeReminderSnooze): CompletableJob {
  reminderSnooze.failure = IllegalStateException("no alarm")
  return startSnooze(reminderSnooze)
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.startSnooze(reminderSnooze: FakeReminderSnooze): CompletableJob {
  val holdUp = Job()
  reminderSnooze.heldUpBy = holdUp
  onNodeWithText("Snooze").performClick()
  return holdUp
}

internal fun HomeTestHarness.holdUpSaves(count: Int): List<CompletableDeferred<Unit>> {
  val holdUps = List(count) { CompletableDeferred<Unit>() }
  val next = holdUps.iterator()
  scheduleDao.onBeforeTransaction = { next.next().await() }
  return holdUps
}

internal fun reminderAt(time: LocalTime) = DoseAnswer(onReminderDay(time))

internal fun instantOnReminderDay(time: LocalTime): Instant = onReminderDay(time).toInstant(TimeZone.UTC)

private fun onReminderDay(time: LocalTime) = LocalDateTime(2026, 12, 15, time.hour, time.minute)

@OptIn(KoinExperimentalAPI::class)
internal class ScreensAroundAReminder(
  private val harness: HomeTestHarness,
  today: Module = todayWithSnoozeResults(harness),
) {
  private val backStack = mutableStateListOf<NavKey>(Home)
  val navigator = harness.navigator.apply { attach(backStack) }
  val phone = Phone()
  val backSwipe = BackSwipe()
  private val viewModels = object : ViewModelStoreOwner {
    override val viewModelStore = harness.viewModelStore
  }
  private val koin = koinApplication {
    modules(
      doseAnswerUiModule,
      today,
      module {
        single { navigator }
        single { ScreenTitleFocus() }
        single { harness.doses }
        single { harness.intakes }
        single { harness.screenWrites }
        single { harness.failedAnswers }
        single<Clock> { harness.clock }
        single<TimeZoneProvider> { harness.timeZoneProvider }
        single { harness.snooze.notices }
        factory { harness.snooze.doseAnswerSnooze() }
      },
    )
  }

  suspend fun addDaily(name: String, vararg times: LocalTime) {
    harness.addDailyMed(name, times.map { ScheduleTime(it, Amount.parse("1")) })
  }

  @Composable
  fun Content() = CompositionLocalProvider(
    LocalLifecycleOwner provides phone,
    LocalViewModelStoreOwner provides viewModels,
  ) {
    KoinIsolatedContext(koin) {
      TabsTheme {
        val entries = rememberDecoratedNavEntries(
          backStack = backStack,
          entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
          ),
          entryProvider = koinEntryProvider(),
        )
        backSwipe.Provide { ScreensOf(navigator, entries) }
      }
    }
  }
}

@OptIn(KoinExperimentalAPI::class)
internal fun todayWithSnoozeResults(harness: HomeTestHarness) = module {
  navigation<Home> {
    val snackbars = remember { SnackbarLayers() }
    val unread by harness.snooze.notices.unread.collectAsStateWithLifecycle()
    Scaffold(snackbarHost = { TabsSnackbarHost(snackbars) }) { Text("Today") }
    SnoozeNoticeEffect(
      unread = unread,
      is24Hour = true,
      snackbars = snackbars,
      returnFocus = {},
      onAcknowledge = harness.snooze.notices::acknowledge,
    )
  }
}

internal class Phone : LifecycleOwner {
  override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }

  fun moveTo(state: Lifecycle.State) {
    lifecycle.currentState = state
  }
}
