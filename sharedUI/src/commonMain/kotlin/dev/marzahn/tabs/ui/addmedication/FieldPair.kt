package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme

@Composable
internal fun FieldPair(
  widestField: Dp,
  gap: Dp,
  first: @Composable (fieldWidth: Dp) -> Unit,
  second: @Composable (fieldWidth: Dp) -> Unit,
  modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier.fillMaxWidth()) {
  val half = with(LocalDensity.current) { ((constraints.maxWidth - gap.roundToPx()) / 2).toDp() }
  val fieldWidth = if (widestField <= half) half else maxWidth
  FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
    Box(Modifier.width(fieldWidth)) { first(fieldWidth) }
    Box(Modifier.width(fieldWidth)) { second(fieldWidth) }
  }
}

@Composable
@ReadOnlyComposable
internal fun fieldWidthAround(text: Dp): Dp = text + TabsTheme.spacing.large * 2

@Composable
@ReadOnlyComposable
internal fun fieldIconWidth(): Dp = TabsTheme.sizes.minTouchTarget - TabsTheme.spacing.medium
