package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_fraction_half
import dev.marzahn.tabs.ui.resources.add_medication_fraction_half_spoken
import dev.marzahn.tabs.ui.resources.add_medication_fraction_quarter
import dev.marzahn.tabs.ui.resources.add_medication_fraction_quarter_spoken
import dev.marzahn.tabs.ui.resources.add_medication_fraction_three_quarters
import dev.marzahn.tabs.ui.resources.add_medication_fraction_three_quarters_spoken
import dev.marzahn.tabs.ui.resources.ic_addmed_check
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ChipIconSize = 16.dp

@Composable
internal fun FractionChips(
  selectedFraction: AmountFraction?,
  onFractionToggle: (AmountFraction) -> Unit,
  modifier: Modifier = Modifier,
) {
  AmountFraction.entries.forEach { fraction ->
    FractionChip(
      fraction = fraction,
      selected = selectedFraction == fraction,
      onClick = { onFractionToggle(fraction) },
      modifier = modifier,
    )
  }
}

@Composable
private fun FractionChip(
  fraction: AmountFraction,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { FractionLabel(fraction) },
    leadingIcon = if (selected) {
      {
        Icon(
          painter = painterResource(Res.drawable.ic_addmed_check),
          contentDescription = null,
          modifier = Modifier.size(ChipIconSize),
        )
      }
    } else {
      null
    },
    colors = FilterChipDefaults.filterChipColors(
      selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
      selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
      selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ),
    modifier = modifier.heightIn(min = TabsTheme.sizes.minTouchTarget),
  )
}

@Composable
internal fun FractionLabel(fraction: AmountFraction) {
  val words = fractionWords(fraction)
  val spoken = stringResource(words.spoken)
  Text(stringResource(words.symbol), Modifier.clearAndSetSemantics { contentDescription = spoken })
}

private data class FractionWords(val symbol: StringResource, val spoken: StringResource)

private fun fractionWords(fraction: AmountFraction): FractionWords = when (fraction) {
  AmountFraction.Quarter ->
    FractionWords(Res.string.add_medication_fraction_quarter, Res.string.add_medication_fraction_quarter_spoken)
  AmountFraction.Half ->
    FractionWords(Res.string.add_medication_fraction_half, Res.string.add_medication_fraction_half_spoken)
  AmountFraction.ThreeQuarters -> FractionWords(
    symbol = Res.string.add_medication_fraction_three_quarters,
    spoken = Res.string.add_medication_fraction_three_quarters_spoken,
  )
}
