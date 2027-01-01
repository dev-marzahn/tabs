package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.rememberFindItemUnderScreenReader
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.snooze.FocusAfterSnoozeGoesEffect

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SheetTitle(
  text: String,
  isSnoozeShown: Boolean,
  modifier: Modifier = Modifier,
  screenReader: ScreenReader = rememberScreenReader(),
  findItemUnderScreenReader: () -> ItemUnderScreenReader? = rememberFindItemUnderScreenReader(),
) {
  val title = remember { FocusRequester() }
  FocusAfterSnoozeGoesEffect(isSnoozeShown, nextFocus = title, screenReader, findItemUnderScreenReader)
  Text(
    text = text,
    modifier = modifier
      .focusRequester(title)
      .focusProperties { canFocus = screenReader.isExploringByTouch }
      .focusable(),
    color = MaterialTheme.colorScheme.onSurface,
    style = MaterialTheme.typography.headlineSmallEmphasized,
  )
}
