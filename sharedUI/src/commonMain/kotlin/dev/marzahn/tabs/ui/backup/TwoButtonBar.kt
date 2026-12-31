package dev.marzahn.tabs.ui.backup

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.BottomBar
import dev.marzahn.tabs.ui.common.PairedButton
import dev.marzahn.tabs.ui.common.TabsButtonPair
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TwoButtonBar(
  outlinedLabel: StringResource,
  onOutlinedClick: () -> Unit,
  filledLabel: StringResource,
  onFilledClick: () -> Unit,
) {
  BottomBar {
    TabsButtonPair(
      first = PairedButton(stringResource(outlinedLabel), TabsButtonStyle.Outlined, onOutlinedClick),
      last = PairedButton(stringResource(filledLabel), TabsButtonStyle.Filled, onFilledClick),
    )
  }
}
