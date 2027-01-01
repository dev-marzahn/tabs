package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.ui.common.LongestWaitForScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.moveOnceLanded
import dev.marzahn.tabs.ui.common.rememberFindItemUnderScreenReader
import dev.marzahn.tabs.ui.common.rememberScreenReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal class AnsweredDoseFocus(private val screenReader: ScreenReader) {
  private val row = FocusRequester()
  private var lastOnSheet by mutableStateOf<HomeDoseItem?>(null)

  fun rowModifier(dose: DoseRef): Modifier = if (dose == lastOnSheet?.dose?.ref) {
    Modifier
      .focusRequester(row)
      .focusProperties { if (screenReader.isExploringByTouch) canFocus = true }
  } else {
    Modifier
  }

  @Composable
  fun AfterSheetEffect(content: HomeUiState.Content, showWholeRow: suspend (DoseRef) -> Unit) {
    val findItemUnderScreenReader = rememberFindItemUnderScreenReader()
    val latest by rememberUpdatedState(content)
    val latestShowWholeRow by rememberUpdatedState(showWholeRow)
    val onSheet = content.doseSheet?.item
    val closed = lastOnSheet
    if (onSheet != null) {
      SideEffect { lastOnSheet = onSheet }
    } else if (closed != null) {
      LaunchedEffect(closed) {
        val answered = withTimeoutOrNull(LongestWaitForScreenReader) {
          snapshotFlow { latest.findDose(closed.dose.ref) }.first { it?.state != closed.state }
        }
        if (answered != null) {
          screenReader.moveOnceLanded(findItemUnderScreenReader) {
            latestShowWholeRow(closed.dose.ref)
            row.requestFocusOnceReported()
          }
        }
        lastOnSheet = null
      }
    }
  }
}

private fun HomeUiState.Content.findDose(ref: DoseRef): HomeDoseItem? =
  (body as? HomeBody.Schedule)?.groups?.firstNotNullOfOrNull { group -> group.doses.find { it.dose.ref == ref } }

@Composable
internal fun rememberAnsweredDoseFocus(): AnsweredDoseFocus {
  val screenReader = rememberScreenReader()
  return remember(screenReader) { AnsweredDoseFocus(screenReader) }
}
