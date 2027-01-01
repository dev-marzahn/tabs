package dev.marzahn.tabs.ui.common

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_fraction_half
import dev.marzahn.tabs.ui.resources.add_medication_fraction_half_spoken
import dev.marzahn.tabs.ui.resources.add_medication_fraction_quarter
import dev.marzahn.tabs.ui.resources.add_medication_fraction_quarter_spoken
import dev.marzahn.tabs.ui.resources.add_medication_fraction_three_quarters
import dev.marzahn.tabs.ui.resources.add_medication_fraction_three_quarters_spoken
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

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
