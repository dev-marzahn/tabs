package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.theme.TabsTheme

private val FractionTogglesWidth = 192.dp

@Composable
internal fun FractionsPart(
  inputMode: AmountInputMode,
  selectedFraction: AmountFraction?,
  onFractionToggle: (AmountFraction) -> Unit,
) = FormPart(isShown = inputMode == AmountInputMode.Fractional) {
  ConnectedToggles(
    options = AmountFraction.entries,
    isSelected = { it == selectedFraction },
    onTap = onFractionToggle,
    enabled = true,
    modifier = Modifier.padding(top = TabsTheme.spacing.medium).width(FractionTogglesWidth),
  ) { FractionLabel(it) }
}
