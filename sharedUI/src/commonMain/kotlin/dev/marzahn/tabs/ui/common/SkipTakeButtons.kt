package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_skip
import dev.marzahn.tabs.ui.resources.common_take
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SkipTakeButtons(
  onSkip: () -> Unit,
  onTake: () -> Unit,
  takeStyle: TabsButtonStyle,
  takeIcon: DrawableResource,
  takeEnabled: Boolean = true,
) {
  TabsButtonPair(
    first = PairedButton(stringResource(Res.string.common_skip), TabsButtonStyle.Outlined, onSkip),
    last = PairedButton(stringResource(Res.string.common_take), takeStyle, onTake, takeIcon, takeEnabled),
  )
}
