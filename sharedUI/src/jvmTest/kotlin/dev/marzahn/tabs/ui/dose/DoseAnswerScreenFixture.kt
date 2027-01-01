package dev.marzahn.tabs.ui.dose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.snooze.SnoozeNotice
import dev.marzahn.tabs.ui.snooze.SnoozeResult
import dev.marzahn.tabs.ui.test.ProvideScreenTitleFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.koin.compose.koinInject

internal const val SNOOZE_FAILED = "Tabs couldn't snooze this reminder, so it may not come back. Try again."

@OptIn(ExperimentalTestApi::class)
internal class DoseAnswerScreenFixture(initialContent: DoseAnswerContentState) {
  private var state by mutableStateOf(DoseAnswerUiState(DUE_AT, initialContent))
  private var snoozeFailures by mutableStateOf(emptyList<SnoozeNotice>())
  private var isReaderOnSnooze by mutableStateOf(true)
  private val _taps = mutableListOf<String>()
  val taps: List<String> = _taps

  var readerMoves = 0
    private set

  fun ComposeUiTest.showScreen(fontScale: Float = 1f) = setContent { Screen(fontScale) }

  @Composable
  fun Screen(fontScale: Float) =
    CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
      ProvideScreenTitleFocus {
        val screenTitle = koinInject<ScreenTitleFocus>()
        val focus = remember(screenTitle) {
          DoseAnswerFocus(screenTitle, reader) { ItemUnderScreenReader { isReaderOnSnooze } }
        }
        TabsTheme {
          DoseAnswerContent(state, snoozeFailures, is24Hour = true, callbacks = callbacks, focus = focus)
        }
      }
    }

  fun ComposeUiTest.showContent(content: DoseAnswerContentState) {
    show(content)
    waitForIdle()
  }

  fun ComposeUiTest.failWith(result: SnoozeResult) {
    snoozeFailures = listOf(SnoozeNotice(DUE_AT, result))
    waitForIdle()
  }

  fun failToSave() {
    val now = DUE_AT.toInstant(TimeZone.UTC)
    state = state.copy(failedAnswers = listOf(FailedAnswer(DUE_AT, now, restoreId = 0, storedBefore = emptyMap())))
  }

  private fun show(content: DoseAnswerContentState) {
    state = state.copy(content = content)
    isReaderOnSnooze = false
  }

  private fun answer(name: String, answer: DoseItemAnswer, isAnswered: (DoseAnswerItem) -> Boolean) {
    _taps += name
    val content = state.content as? DoseAnswerContentState.Active ?: return
    val items = content.items.map { if (isAnswered(it)) it.copy(answer = answer) else it }
    show(
      if (items.any { it.answer == DoseItemAnswer.Unanswered }) {
        content.copy(items = items)
      } else {
        DoseAnswerContentState.AllAnswered(items)
      },
    )
  }

  private val callbacks = DoseAnswerCallbacks(
    onNavigateToToday = { _taps += "Today" },
    onToggleExpand = { _taps += "Row" },
    onOpenTimePicker = { _taps += "Taken at" },
    onDismissTimePicker = {},
    onConfirmTakenTime = { _, _ -> },
    onEditAmount = { _taps += "Amount" },
    onConfirmAmount = { _, _ -> },
    onTake = { ref -> answer("Take", TAKEN) { it.doseRef == ref } },
    onSkip = { ref -> answer("Skip", DoseItemAnswer.Skipped) { it.doseRef == ref } },
    onTakeAll = { answer("Take all", TAKEN) { it.answer == DoseItemAnswer.Unanswered } },
    onFailedAnswersSaid = { said -> state = state.copy(failedAnswers = state.failedAnswers - said.toSet()) },
    onSnooze = { _taps += "Snooze" },
    onAcknowledgeSnoozeFailure = { snoozeFailures = emptyList() },
  )

  private val reader = object : ScreenReader {
    override val isExploringByTouch = true

    override fun moveToFocusedItem() {
      readerMoves++
    }

    override fun announce(text: String) = Unit
  }

  companion object {
    private val DUE_AT = LocalDateTime(2026, 12, 15, 8, 0)
    private val TAKEN = DoseItemAnswer.Taken(LocalDateTime(2026, 12, 15, 8, 12), Amount.parse("1"))

    val everyDoseAnswered = DoseAnswerContentState.AllAnswered(listOf(dose("Examplin 10 mg", answer = TAKEN)))

    fun oneDoseToAnswer(isSnoozeOffered: Boolean) = dosesToAnswer("Examplin 10 mg", isSnoozeOffered = isSnoozeOffered)

    fun dosesToAnswer(vararg titles: String, isSnoozeOffered: Boolean = true) = DoseAnswerContentState.Active(
      items = titles.map { dose(it, DoseItemAnswer.Unanswered) },
      takenAt = LocalTime(8, 12),
      isTakenAtNow = true,
      isSnoozeOffered = isSnoozeOffered,
    )

    private fun dose(title: String, answer: DoseItemAnswer) = DoseAnswerItem(
      doseRef = DoseRef(scheduleId = title.hashCode().toLong(), scheduledAt = DUE_AT),
      medicationId = 1,
      medicationTitle = title,
      form = MedicationForm.Tablet,
      unit = "tablet",
      scheduledAmount = Amount.parse("1"),
      effectiveAmount = Amount.parse("1"),
      answer = answer,
      isExpanded = false,
    )
  }
}
