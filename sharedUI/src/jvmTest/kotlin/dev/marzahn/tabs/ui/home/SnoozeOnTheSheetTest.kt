package dev.marzahn.tabs.ui.home

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.rememberFullHeightSheetState
import dev.marzahn.tabs.ui.snooze.SnoozeOffer
import dev.marzahn.tabs.ui.snooze.SnoozeRequest
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val LINE = "Snoozes the reminder for the 2 unanswered doses due at 08:00."
private const val BUTTON_WITH_LINE = "Snooze, snoozes the reminder for the 2 unanswered doses due at 08:00"

@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3Api::class)
class SnoozeOnTheSheetTest {
  private val today = LocalDate(2026, 12, 15)
  private val dueAt = LocalDateTime(today, LocalTime(8, 0))
  private val request = SnoozeRequest(dueAt, setOf(DoseRef(scheduleId = 1, scheduledAt = dueAt)))
  private val tapped = mutableListOf<SnoozeRequest>()
  private var isSnoozeShown by mutableStateOf(true)
  private val phoneReader = RecordingReader()

  @Test
  fun withSeveralDosesTheLineIsShownAndReadOnceWithTheButton() = runComposeUiTest {
    showSheet(snooze(dueCount = 2))

    onNodeWithContentDescription(BUTTON_WITH_LINE).assertIsDisplayed().assertHasClickAction()
    onNodeWithText(LINE).assertDoesNotExist()
    onNodeWithText("Snooze", useUnmergedTree = true).assertDoesNotExist()
    onNodeWithContentDescription(BUTTON_WITH_LINE).performClick()
    assertEquals(listOf(request), tapped)
  }

  @Test
  fun withOneDoseTheButtonStandsAlone() = runComposeUiTest {
    showSheet(snooze(dueCount = 1))

    onNodeWithText("Snooze").assertIsDisplayed().assertHasClickAction()
    onNodeWithContentDescription("Snooze,", substring = true).assertDoesNotExist()
  }

  @Test
  fun withoutAnOfferThereIsNoSnooze() = runComposeUiTest {
    showSheet(snooze = null)

    onNodeWithText("Skip").assertIsDisplayed()
    onNodeWithText("Snooze").assertDoesNotExist()
  }

  @Test
  fun snoozeFillsTheSheetBelowSkipAndTake() = runComposeUiTest {
    showSheet(snooze(dueCount = 1))

    val skip = onNodeWithText("Skip").getUnclippedBoundsInRoot()
    val take = onNodeWithText("Take").getUnclippedBoundsInRoot()
    val button = onNodeWithText("Snooze").getUnclippedBoundsInRoot()
    assertEquals(skip.left, button.left)
    assertEquals(take.right, button.right)
    assertTrue(button.top >= maxOf(skip.bottom, take.bottom))
  }

  @Test
  fun theLabelIsWholeAtTheLargestFontSize() = runComposeUiTest {
    showSheet(snooze(dueCount = 1), fontScale = 2f)

    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText("Snooze", useUnmergedTree = true)
      .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read -> val _ = read(layouts) }
    assertEquals(1, layouts.single().lineCount)
    assertFalse(layouts.single().didOverflowHeight)
  }

  @Test
  fun whenSnoozeGoesFromUnderTheScreenReaderTheTitleTakesFocus() = runComposeUiTest {
    showTitle(itemUnderReader = ItemUnderScreenReader { isSnoozeShown })

    isSnoozeShown = false
    waitForIdle()

    onNodeWithText("Examplin 10 mg").assertIsFocused()
    assertEquals(1, phoneReader.moves)
  }

  @Test
  fun whenSnoozeGoesWhileTheScreenReaderIsElsewhereFocusStays() = runComposeUiTest {
    showTitle(itemUnderReader = ItemUnderScreenReader { true })

    isSnoozeShown = false
    waitForIdle()

    onNodeWithText("Examplin 10 mg").assertIsNotFocused()
    assertEquals(0, phoneReader.moves)
  }

  private fun ComposeUiTest.showTitle(itemUnderReader: ItemUnderScreenReader) = setContent {
    SheetTitle(
      text = "Examplin 10 mg",
      isSnoozeShown = isSnoozeShown,
      screenReader = phoneReader,
      findItemUnderScreenReader = { itemUnderReader },
    )
  }

  private fun snooze(dueCount: Int) = SnoozeOffer(request, dueCount)

  private fun ComposeUiTest.showSheet(snooze: SnoozeOffer?, fontScale: Float = 1f) = setContent {
    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
      TabsTheme {
        DoseBottomSheet(
          sheet = sheet(snooze),
          sheetState = rememberFullHeightSheetState(),
          is24Hour = true,
          onSelectTakenDate = {},
          onSelectTakenTime = {},
          answerActions = DoseAnswerActions(onTake = {}, onSkip = {}, onClearAnswer = {}),
          onDismiss = {},
          onSnooze = { tapped += it },
        )
      }
    }
  }

  private fun sheet(snooze: SnoozeOffer?) = DoseSheetState(
    item = HomeDoseItem(
      dose = Dose(
        medication = Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
        scheduleId = 1,
        scheduledAt = dueAt,
        fireAt = dueAt.toInstant(TimeZone.UTC),
        amount = Amount.parse("1"),
        missedAt = LocalDateTime(2026, 12, 16, 0, 0).toInstant(TimeZone.UTC),
      ),
      state = DoseDisplayState.Due,
      isYesterday = false,
    ),
    selectedDate = today,
    selectedTakenAt = LocalTime(8, 12),
    isNow = true,
    isLaterThanNow = false,
    canPickYesterday = false,
    yesterdayDate = LocalDate(2026, 12, 14),
    todayDate = today,
    snooze = snooze,
  )

  private class RecordingReader : ScreenReader {
    var moves = 0
    override val isExploringByTouch = true

    override fun moveToFocusedItem() {
      moves++
    }

    override fun announce(text: String) = Unit
  }
}
