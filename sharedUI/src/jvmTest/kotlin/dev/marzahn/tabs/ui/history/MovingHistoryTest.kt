package dev.marzahn.tabs.ui.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.navigation.AnimationsOff
import dev.marzahn.tabs.ui.navigation.FRAME_MILLIS
import dev.marzahn.tabs.ui.navigation.MID_CHANGE_MILLIS
import dev.marzahn.tabs.ui.navigation.SWITCH_MILLIS
import dev.marzahn.tabs.ui.navigation.advance
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.navigation.assertClose
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertTrue

private const val NOTHING_TO_COUNT = "Nothing to count yet"
private val today = LocalDate(2026, 12, 15)

@OptIn(ExperimentalTestApi::class)
class MovingHistoryTest {
  private var daysAgo by mutableIntStateOf(0)
  private var tab by mutableStateOf(HistoryTab.ByDay)
  private var intakesPerDay = 1

  @Test
  fun anEarlierDayComesFromTheStartAndALaterOneFromTheEndUnderADayBarThatStays() = runWithHistory {
    val rowAtRest = leftOfRow(0)
    val barAtRest = leftOfDayBar()

    daysAgo = 1
    advance(MID_CHANGE_MILLIS)
    assertTrue(leftOfRow(1) < rowAtRest)
    assertClose(barAtRest, leftOfDayBar())
    advanceToTheEnd()
    assertClose(rowAtRest, leftOfRow(1))

    daysAgo = 0
    advance(MID_CHANGE_MILLIS)
    assertTrue(leftOfRow(0) > rowAtRest)
    assertClose(barAtRest, leftOfDayBar())
  }

  @Test
  fun daysAskedForWhileOneStillMovesEndOnTheLast() = runWithHistory {
    for (day in 1..4) {
      daysAgo = day
      advance(2 * FRAME_MILLIS)
    }
    advanceToTheEnd()

    onRow(4).assertExists()
    (0..3).forEach { onRow(it).assertDoesNotExist() }
  }

  @Test
  fun adherenceOpensAndByDayComesBackWithTheDayItHad() = runWithHistory {
    daysAgo = 2
    advanceToTheEnd()
    val rowAtRest = leftOfRow(2)

    tab = HistoryTab.Adherence
    advanceToTheEnd()
    onNodeWithText(NOTHING_TO_COUNT).assertExists()
    onRow(2).assertDoesNotExist()

    tab = HistoryTab.ByDay
    advance(MID_CHANGE_MILLIS)
    assertTrue(leftOfRow(2) < rowAtRest)
  }

  @Test
  fun aDayOrViewAskedForAgainWhileItStillLeavesStartsAtItsTop() {
    intakesPerDay = 30
    runWithHistory {
      val topAtRest = topOfRow(0)
      val leaveAndComeBack = listOf(
        { daysAgo = 1 } to { daysAgo = 0 },
        { tab = HistoryTab.Adherence } to { tab = HistoryTab.ByDay },
      )
      for ((leave, comeBack) in leaveAndComeBack) {
        onNode(hasScrollToIndexAction()).performScrollToIndex(intakesPerDay)
        advanceToTheEnd()
        onRow(0).assertDoesNotExist()

        leave()
        advance(2 * FRAME_MILLIS)
        comeBack()
        advanceToTheEnd()
        assertClose(topAtRest, topOfRow(0))
      }
    }
  }

  @Test
  fun withAnimationsOffADayAndAViewAreThereAtOnce() = runWithHistory(AnimationsOff) {
    daysAgo = 1
    advance(SWITCH_MILLIS)
    onRow(0).assertDoesNotExist()
    onRow(1).assertExists()

    tab = HistoryTab.Adherence
    advance(SWITCH_MILLIS)
    onRow(1).assertDoesNotExist()
    onNodeWithText(NOTHING_TO_COUNT).assertExists()
  }

  private fun runWithHistory(
    effectContext: CoroutineContext = EmptyCoroutineContext,
    test: ComposeUiTest.() -> Unit,
  ) = runComposeUiTest(ComposeUiTestConfig(effectContext = effectContext)) {
    mainClock.autoAdvance = false
    setContent {
      ProvideScreenTitleFocus {
        TabsTheme { HistoryScreenContent(content(), is24Hour = true, actions = NoActions) }
      }
    }
    advanceToTheEnd()
    test()
  }

  private fun ComposeUiTest.onRow(daysAgo: Int) =
    onNodeWithContentDescription("Examplin $daysAgo,", substring = true)

  private fun ComposeUiTest.leftOfRow(daysAgo: Int) = onRow(daysAgo).fetchSemanticsNode().positionInRoot.x

  private fun ComposeUiTest.topOfRow(daysAgo: Int) = onRow(daysAgo).fetchSemanticsNode().positionInRoot.y

  private fun ComposeUiTest.leftOfDayBar() =
    onNodeWithContentDescription("Previous day").fetchSemanticsNode().positionInRoot.x

  private fun content(): HistoryUiState.Content {
    val day = today.minus(daysAgo, DateTimeUnit.DAY)
    val names = listOf("Examplin $daysAgo") + List(intakesPerDay - 1) { "Placebrin $it" }
    val intakes = names.map { intakeOf(it, day) }
    return HistoryUiState.Content(
      selectedTab = tab,
      today = today,
      selectedDate = day,
      earliestDate = null,
      minDate = today.minus(1, DateTimeUnit.MONTH),
      canGoPrevious = true,
      canGoNext = daysAgo > 0,
      dayGroups = listOf(HistoryTimeGroup("group:08:00", LocalTime(8, 0), hasDueDose = false, intakes)),
      adherenceItems = emptyList(),
      missedSheet = null,
      writeErrorId = null,
    )
  }
}

private fun intakeOf(name: String, day: LocalDate) = HistoryEntry.Unscheduled(
  key = "unscheduled:$name",
  medication = Medication(
    name = name,
    strength = null,
    form = MedicationForm.Tablet,
    unit = "tablet",
    isAsNeeded = true,
  ),
  amount = Amount.parse("1"),
  takenAt = LocalDateTime(day, LocalTime(8, 0)),
)

private val NoActions = HistoryScreenActions(
  onBack = {},
  onSelectTab = {},
  onPreviousDay = {},
  onNextDay = {},
  onSelectDate = {},
  onOpenMissedSheet = {},
  onClearWriteError = {},
  missedSheetActions = MissedSheetActions({}, {}, {}, {}, {}),
)
