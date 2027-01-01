package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.common.awaitLayoutIsReported
import dev.marzahn.tabs.ui.common.moveOnceLanded
import dev.marzahn.tabs.ui.common.rememberFindItemUnderScreenReader
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.snooze.FocusAfterSnoozeGoesEffect
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

internal class DoseAnswerFocus(
  private val screenTitle: ScreenTitleFocus,
  val screenReader: ScreenReader,
  private val findItemUnderScreenReader: () -> ItemUnderScreenReader?,
) {
  private val snooze = FocusRequester()
  private val takeAll = FocusRequester()
  private val messageTitle = FocusRequester()

  val snoozeModifier = buttonModifier(snooze)
  val takeAllModifier = buttonModifier(takeAll)
  val messageTitleModifier = Modifier
    .focusRequester(messageTitle)
    .focusProperties { canFocus = screenReader.isExploringByTouch }
    .focusable()

  suspend fun returnToSnoozeOrWhatIsLeft() = screenReader.moveOnceLanded(findItemUnderScreenReader) {
    val _ = snooze.requestFocus() || takeAll.requestFocus() || messageTitle.requestFocus()
  }

  @Composable
  fun AfterSnoozeGoesEffect(isSnoozeOffered: Boolean) = FocusAfterSnoozeGoesEffect(
    isSnoozeShown = isSnoozeOffered,
    nextFocus = takeAll,
    screenReader = screenReader,
    findItemUnderScreenReader = findItemUnderScreenReader,
  )

  @Composable
  fun OnScreenTitleWhileLastAnswersMoveEffect(step: StepToAllAnswered) =
    SideEffect(step.areLastAnswersMoving) { if (step.areLastAnswersMoving) moveTo(screenTitle.requester) }

  @Composable
  fun OnMessageOnceStepIsOverEffect(step: StepToAllAnswered) {
    LaunchedEffect(step) {
      if (!step.hasShownDosesToAnswer) return@LaunchedEffect
      awaitLayoutIsReported()
      snapshotFlow { step.isUnderway }.first { isUnderway -> !isUnderway }
      moveTo(messageTitle)
    }
  }

  private fun moveTo(item: FocusRequester) {
    if (screenReader.isExploringByTouch && item.requestFocus()) screenReader.moveToFocusedItem()
  }

  private fun buttonModifier(requester: FocusRequester) = Modifier
    .focusRequester(requester)
    .focusProperties { if (screenReader.isExploringByTouch) canFocus = true }
}

@Composable
internal fun rememberDoseAnswerFocus(): DoseAnswerFocus {
  val screenTitle = koinInject<ScreenTitleFocus>()
  val screenReader = rememberScreenReader()
  val findItemUnderScreenReader = rememberFindItemUnderScreenReader()
  return remember(screenTitle, screenReader, findItemUnderScreenReader) {
    DoseAnswerFocus(screenTitle, screenReader, findItemUnderScreenReader)
  }
}
