package dev.marzahn.tabs.ui.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import dev.marzahn.tabs.ui.common.ScreenReader
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

private val longestPromptExit = 1.seconds
private val longestSilence = 3.seconds

internal class FocusAfterLanding(
  private val screenReader: ScreenReader,
  private val readerFocus: Flow<ReaderFocus>,
) {
  val isReaderExploring get() = screenReader.isExploringByTouch
  var isLanding by mutableStateOf(false)
    private set

  suspend fun move(requestFocus: suspend () -> Unit) {
    isLanding = true
    try {
      awaitReader { it != ReaderFocus.NotOnScreen }
    } finally {
      isLanding = false
    }
    requestFocus()
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  suspend fun moveWhile(isInFront: () -> Boolean, requestFocus: suspend () -> Unit) {
    val inFront = snapshotFlow(isInFront)
    withTimeoutOrNull(longestPromptExit) { inFront.first { it } } ?: return
    inFront.mapLatest { if (it) move(requestFocus) }.first()
  }

  suspend fun moveThenSay(text: String, requestFocus: () -> Unit) {
    withTimeoutOrNull(longestSilence) {
      move(requestFocus)
      awaitReader { it == ReaderFocus.OnFocusedItem }
    }
    screenReader.announce(text)
  }

  private suspend fun awaitReader(isThere: (ReaderFocus) -> Boolean) {
    if (isReaderExploring) readerFocus.first(isThere)
  }
}

@Composable
internal fun rememberFocusAfterLanding(screenReader: ScreenReader, readerFocus: Flow<ReaderFocus>) =
  remember(screenReader, readerFocus) { FocusAfterLanding(screenReader, readerFocus) }
