package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.Density
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.snooze.SnoozeNotice
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

internal const val SNOOZE_FAILED = "Tabs couldn't snooze this reminder, so it may not come back. Try again."

@OptIn(ExperimentalTestApi::class)
internal class DoseAnswerScreenFixture(initialContent: DoseAnswerContentState) {
  private var state by mutableStateOf(DoseAnswerUiState(DUE_AT, initialContent))
  private var snoozeFailures by mutableStateOf(emptyList<SnoozeNotice>())
  private var isReaderOnSnooze by mutableStateOf(true)

  var readerMoves = 0
    private set

  fun ComposeUiTest.showScreen(fontScale: Float = 1f) {
    val focus = DoseAnswerFocus(RecordingReader()) { ItemUnderScreenReader { isReaderOnSnooze } }
    setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
        ProvideScreenTitleFocus {
          TabsTheme {
            DoseAnswerContent(state, snoozeFailures, is24Hour = true, callbacks = callbacks, focus = focus)
          }
        }
      }
    }
  }

  fun ComposeUiTest.showContent(content: DoseAnswerContentState) {
    state = state.copy(content = content)
    isReaderOnSnooze = false
    waitForIdle()
  }

  fun ComposeUiTest.failWith(result: SnoozeResult) {
    snoozeFailures = listOf(SnoozeNotice(DUE_AT, result))
    waitForIdle()
  }

  fun failToSave() = showWriteError(id = 1)

  private fun showWriteError(id: Int?) {
    val content = state.content as DoseAnswerContentState.Active
    state = state.copy(content = content.copy(writeErrorId = id))
  }

  private val callbacks = DoseAnswerCallbacks(
    onNavigateToToday = {},
    onToggleExpand = {},
    onOpenTimePicker = {},
    onDismissTimePicker = {},
    onConfirmTakenTime = { _, _ -> },
    onEditAmount = {},
    onConfirmAmount = { _, _ -> },
    onTake = {},
    onSkip = {},
    onTakeAll = {},
    onDismissWriteError = { showWriteError(id = null) },
    onSnooze = {},
    onAcknowledgeSnoozeFailure = { snoozeFailures = emptyList() },
  )

  private inner class RecordingReader : ScreenReader {
    override val isExploringByTouch = true

    override fun moveToFocusedItem() {
      readerMoves++
    }

    override fun announce(text: String) = Unit
  }

  companion object {
    private val DUE_AT = LocalDateTime(2026, 12, 15, 8, 0)

    fun oneDoseToAnswer(isSnoozeOffered: Boolean) = DoseAnswerContentState.Active(
      items = listOf(
        DoseAnswerItem(
          doseRef = DoseRef(scheduleId = 1, scheduledAt = DUE_AT),
          medicationId = 1,
          medicationTitle = "Examplin 10 mg",
          form = MedicationForm.Tablet,
          unit = "tablet",
          scheduledAmount = Amount.parse("1"),
          effectiveAmount = Amount.parse("1"),
          answer = DoseItemAnswer.Unanswered,
          isExpanded = false,
        ),
      ),
      takenAt = LocalTime(8, 12),
      isTakenAtNow = true,
      isSnoozeOffered = isSnoozeOffered,
    )
  }
}
