package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.formatUnitWithoutNumber
import dev.marzahn.tabs.ui.addmedication.AmountField
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.FractionChips
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val UnitMaxWidth = 160.dp

internal class QuantityTexts(
  val label: StringResource,
  val spokenLabel: StringResource,
  val help: StringResource,
  val error: StringResource,
)

@Composable
internal fun QuantityInput(
  texts: QuantityTexts,
  form: StockFormUiState.Form<*>,
  focus: FocusRequester,
  onTypedChange: (TypedQuantityChange) -> Unit,
) {
  val unit = formatUnitWithoutNumber(form.medication.unit)
  val errorText = stringResource(texts.error)
  SideEffect(focus) { focus.requestFocus() }

  Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small)) {
    AmountField(
      text = form.typed.text,
      onAmountChange = { text -> onTypedChange { it.copy(text = text) } },
      amountInputMode = form.amountInputMode,
      isError = form.hasError,
      label = stringResource(texts.label),
      spokenLabel = stringResource(texts.spokenLabel, unit),
      unit = unit,
      unitMaxWidth = UnitMaxWidth,
      supportingText = {
        if (form.hasError) {
          Text(errorText, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else {
          Text(stringResource(texts.help))
        }
      },
      modifier = Modifier
        .focusRequester(focus)
        .fillMaxWidth()
        .semantics { if (form.hasError) error(errorText) },
    )
    if (form.amountInputMode == AmountInputMode.Fractional) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small)) {
        FractionChips(form.typed.fraction, onFractionToggle = { tapped -> onTypedChange { it.toggling(tapped) } })
      }
    }
  }
}
