package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.moveOnceLanded
import dev.marzahn.tabs.ui.common.rememberFindItemUnderScreenReader
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.snooze.FocusAfterSnoozeGoesEffect

internal class DoseAnswerFocus(
  private val screenReader: ScreenReader,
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
  fun AfterSnoozeGoesEffect(content: DoseAnswerContentState) {
    val active = content as? DoseAnswerContentState.Active
    FocusAfterSnoozeGoesEffect(
      isSnoozeShown = active?.isSnoozeOffered == true,
      nextFocus = if (active != null) takeAll else messageTitle,
      screenReader = screenReader,
      findItemUnderScreenReader = findItemUnderScreenReader,
    )
  }

  private fun buttonModifier(requester: FocusRequester) = Modifier
    .focusRequester(requester)
    .focusProperties { if (screenReader.isExploringByTouch) canFocus = true }
}

@Composable
internal fun rememberDoseAnswerFocus(): DoseAnswerFocus {
  val screenReader = rememberScreenReader()
  val findItemUnderScreenReader = rememberFindItemUnderScreenReader()
  return remember(screenReader, findItemUnderScreenReader) { DoseAnswerFocus(screenReader, findItemUnderScreenReader) }
}
