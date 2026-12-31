package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.FieldSupportingText
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.RetainedLaunchedEffect
import dev.marzahn.tabs.ui.common.SegmentedRows
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_refill_another_quantity
import dev.marzahn.tabs.ui.resources.add_refill_choice_error
import dev.marzahn.tabs.ui.resources.add_refill_no_pack_size_help
import dev.marzahn.tabs.ui.resources.add_refill_quantity
import dev.marzahn.tabs.ui.resources.add_refill_quantity_error
import dev.marzahn.tabs.ui.resources.add_refill_quantity_help
import dev.marzahn.tabs.ui.resources.add_refill_quantity_spoken
import dev.marzahn.tabs.ui.resources.add_refill_question
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

private val ChoiceMinHeight = 56.dp

@Composable
internal fun ColumnScope.AddRefillFields(
  form: StockFormUiState.Form<AddRefillContent>,
  errorFocus: FocusRequester,
  onChoose: (RefillChoice) -> Unit,
  onTypedChange: (TypedQuantityChange) -> Unit,
) {
  val choice = form.content.choice
  val hasPackSizes = form.content.packSizes.isNotEmpty()
  val choiceError = stringResource(Res.string.add_refill_choice_error)
    .takeIf { choice == null && StockFormField.Quantity in form.errors }
  StockFormMedication(form.medication)
  FormSection(stringResource(Res.string.add_refill_question), spacing = TabsTheme.spacing.small) {
    if (hasPackSizes) RefillChoices(form.content, form.medication.unit, choiceError, errorFocus, onChoose)
    choiceError?.let {
      FieldSupportingText(it, isError = true, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    if (choice == RefillChoice.AnotherQuantity) {
      RetainedLaunchedEffect(Unit) { errorFocus.requestFocus() }
      QuantityInput(quantityTexts(hasPackSizes), form, errorFocus, onTypedChange)
    }
  }
  RefillFacts(form.medication.unit, form.content.stock.level, form.afterRefill)
}

private fun quantityTexts(hasPackSizes: Boolean) = QuantityTexts(
  label = Res.string.add_refill_quantity,
  spokenLabel = Res.string.add_refill_quantity_spoken,
  help = if (hasPackSizes) Res.string.add_refill_quantity_help else Res.string.add_refill_no_pack_size_help,
  error = Res.string.add_refill_quantity_error,
)

@Composable
private fun RefillChoices(
  content: AddRefillContent,
  unit: String,
  errorText: String?,
  errorFocus: FocusRequester,
  onChoose: (RefillChoice) -> Unit,
) {
  val choices = content.packSizes.map(RefillChoice::Pack) + RefillChoice.AnotherQuantity
  SegmentedRows(Modifier.selectableGroup()) {
    choices.forEachIndexed { index, choice ->
      val takesErrorFocus = index == 0 && content.choice == null
      ChoiceRow(
        label = when (choice) {
          is RefillChoice.Pack -> formatAmountWithUnit(choice.size, unit)
          RefillChoice.AnotherQuantity -> stringResource(Res.string.add_refill_another_quantity)
        },
        isSelected = choice == content.choice,
        onClick = { onChoose(choice) },
        modifier = Modifier
          .clip(segmentedItemShape(index, choices.size))
          .then(if (takesErrorFocus) Modifier.errorTarget(errorFocus, errorText) else Modifier),
      )
    }
  }
}

private fun Modifier.errorTarget(focus: FocusRequester, errorText: String?): Modifier = this
  .focusRequester(focus)
  .focusProperties { canFocus = true }
  .semantics { errorText?.let(::error) }

@Composable
private fun ChoiceRow(label: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier
      .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
      .background(TabsTheme.colors.rowContainer)
      .fillMaxWidth()
      .heightIn(min = ChoiceMinHeight)
      .padding(horizontal = TabsTheme.spacing.large, vertical = TabsTheme.spacing.medium),
    horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.large),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = isSelected, onClick = null)
    Text(label, style = MaterialTheme.typography.bodyLarge)
  }
}
