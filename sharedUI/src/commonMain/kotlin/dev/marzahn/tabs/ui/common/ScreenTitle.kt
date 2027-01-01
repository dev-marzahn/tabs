package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.focusable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import org.koin.compose.koinInject

@Composable
internal fun ScreenTitle(
  text: String,
  style: TextStyle = MaterialTheme.typography.titleLarge,
  maxLines: Int = Int.MAX_VALUE,
  screenReader: ScreenReader = rememberScreenReader(),
  isInView: () -> Boolean = { true },
) {
  val focus = koinInject<ScreenTitleFocus>()
  DisposableEffect(focus) {
    focus.titleAppeared()
    onDispose(focus::titleGone)
  }
  Text(
    text = text,
    style = style,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier
      .focusRequester(focus.requester)
      .focusProperties { canFocus = screenReader.isExploringByTouch && isInView() }
      .focusable(),
  )
}
