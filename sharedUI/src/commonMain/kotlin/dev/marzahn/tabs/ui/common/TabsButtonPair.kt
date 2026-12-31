package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun TabsButtonPair(first: PairedButton, last: PairedButton) {
  val widthNeeded = maxOf(first.widthOnOneLine(), last.widthOnOneLine())
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val spareWidth = (maxWidth - TabsTheme.spacing.small) / 2 - widthNeeded
    if (spareWidth > 0.dp) {
      SideBySide(first, last, spareWidth)
    } else {
      StackedTabsButtons(listOf(last, first), gap = TabsTheme.spacing.medium)
    }
  }
}

@Composable
internal fun StackedTabsButtons(topDown: List<PairedButton>, gap: Dp) {
  Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap)) {
    topDown.forEach { FullWidthButton(it) }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SideBySide(first: PairedButton, last: PairedButton, spareWidth: Dp) {
  ButtonGroup(
    overflowIndicator = {},
    horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small),
  ) {
    listOf(first, last).forEach { button ->
      customItem(
        menuContent = {},
        buttonGroupContent = {
          val presses = remember { MutableInteractionSource() }
          OneLineButton(button, presses, Modifier.weight(1f).animateWidth(presses, spareWidth))
        },
      )
    }
  }
}

@Composable
private fun OneLineButton(button: PairedButton, presses: MutableInteractionSource, modifier: Modifier = Modifier) {
  TabsButton(
    style = button.style,
    onClick = button.onClick,
    modifier = modifier.then(button.modifier),
    size = TabsButtonSize.Medium,
    enabled = button.enabled,
    interactionSource = presses,
  ) {
    if (button.icon != null) TabsButtonIcon(button.icon, TabsButtonSize.Medium)
    Text(button.label, Modifier.wrapContentWidth(unbounded = true))
  }
}

@Composable
private fun FullWidthButton(button: PairedButton) {
  TabsButton(
    label = button.label,
    onClick = button.onClick,
    style = button.style,
    modifier = Modifier.fillMaxWidth().then(button.modifier),
    size = TabsButtonSize.Medium,
    icon = button.icon,
    enabled = button.enabled,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PairedButton.widthOnOneLine(): Dp {
  val height = TabsButtonSize.Medium.height
  val direction = LocalLayoutDirection.current
  val label = rememberTextMeasurer().measure(label, ButtonDefaults.textStyleFor(height), softWrap = false)
  val labelWidth = with(LocalDensity.current) { label.size.width.toDp() }
  val iconWidth = if (icon == null) 0.dp else ButtonDefaults.iconSizeFor(height) + ButtonDefaults.iconSpacingFor(height)
  val padding = ButtonDefaults.contentPaddingFor(height)
  return padding.calculateStartPadding(direction) + iconWidth + labelWidth + padding.calculateEndPadding(direction)
}
