package dev.marzahn.tabs.ui.firstrun

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.TabsButtonSize
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.WideTabsButton
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FirstRunActions(
  state: FirstRunUiState,
  onPrimaryAction: () -> Unit,
  onSecondaryAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val labels = firstRunActionLabelResources(state.currentPage)
  Column(
    modifier.padding(vertical = spacing.screenMargin),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (state.showPageDots) {
      Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
        repeat(state.pageCount) { index -> PageDot(isCurrent = index == state.currentIndex) }
      }
      Spacer(modifier = Modifier.height(spacing.extraLarge))
    }

    WideTabsButton(stringResource(labels.primary), onPrimaryAction, TabsButtonStyle.Filled)

    FormPart(shown = labels.secondary, keyOf = { FirstRunActionLabelResources::secondary }) { label ->
      Box(Modifier.padding(top = spacing.small)) {
        WideTabsButton(stringResource(label), onSecondaryAction, TabsButtonStyle.Text, TabsButtonSize.Small)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageDot(isCurrent: Boolean) {
  val sizes = TabsTheme.sizes
  val colors = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val width by animateDpAsState(
    if (isCurrent) sizes.pageDotActiveWidth else sizes.pageDotHeight,
    motion.defaultSpatialSpec(),
  )
  val color by animateColorAsState(
    if (isCurrent) colors.primary else colors.outlineVariant,
    motion.defaultEffectsSpec(),
  )
  Box(Modifier.size(width, sizes.pageDotHeight).background(color, CircleShape))
}
