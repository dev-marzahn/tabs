package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.common.rememberScreenReader
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject

internal class TodayTitleFocus(
  private val screenReader: ScreenReader,
  private val titleFocus: ScreenTitleFocus,
  private val findItemUnderScreenReader: () -> ItemUnderScreenReader?,
) {
  suspend fun moveOnceReaderIsBackOnToday() {
    if (!screenReader.isExploringByTouch) return
    awaitScreenReaderLands(findItemUnderScreenReader)
    withTimeoutOrNull(LongestWaitForScreenReader) { titleFocus.moveToTitleOnceShown { true } }
    screenReader.moveToFocusedItem()
  }
}

@Composable
internal fun rememberTodayTitleFocus(): TodayTitleFocus {
  val screenReader = rememberScreenReader()
  val titleFocus = koinInject<ScreenTitleFocus>()
  val findItemUnderScreenReader = rememberFindItemUnderScreenReader()
  return remember(screenReader, titleFocus, findItemUnderScreenReader) {
    TodayTitleFocus(screenReader, titleFocus, findItemUnderScreenReader)
  }
}
