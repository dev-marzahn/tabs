package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.logic.model.formatUnitWithoutNumber
import dev.marzahn.tabs.ui.common.AmountInputMode
import dev.marzahn.tabs.ui.common.FieldLabel
import dev.marzahn.tabs.ui.common.FieldSupport
import dev.marzahn.tabs.ui.common.FractionsPart
import dev.marzahn.tabs.ui.common.QuantityTextField
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal class QuantityTexts(
  val label: StringResource,
  val spokenLabel: StringResource,
  val help: StringResource,
  val error: StringResource,
)

internal class StockNumberWords(
  val label: String,
  val spokenLabel: String,
  val unit: String,
  val help: String,
  val error: String,
)

@Composable
internal fun QuantityInput(
  texts: QuantityTexts,
  form: StockFormUiState.Form<*>,
  focus: FocusRequester,
  onTypedChange: (TypedQuantityChange) -> Unit,
) {
  val unit = formatUnitWithoutNumber(form.medication.unit)
  Column {
    StockNumberField(
      words = StockNumberWords(
        label = stringResource(texts.label),
        spokenLabel = stringResource(texts.spokenLabel, unit),
        unit = unit,
        help = stringResource(texts.help),
        error = stringResource(texts.error),
      ),
      text = form.typed.text,
      inputMode = form.amountInputMode,
      isError = StockFormField.Quantity in form.errors,
      focus = focus,
      onTextChange = { text -> onTypedChange { it.copy(text = text) } },
    )
    FractionsPart(
      inputMode = form.amountInputMode,
      selectedFraction = form.typed.fraction,
      onFractionToggle = { tapped -> onTypedChange { it.toggling(tapped) } },
    )
  }
}

@Composable
internal fun StockNumberField(
  words: StockNumberWords,
  text: String,
  inputMode: AmountInputMode,
  isError: Boolean,
  focus: FocusRequester,
  onTextChange: (String) -> Unit,
) {
  QuantityTextField(
    text = text,
    onTextChange = onTextChange,
    inputMode = inputMode,
    unit = words.unit,
    support = FieldSupport(if (isError) words.error else words.help, isError, isAnnounced = isError),
    modifier = Modifier
      .focusRequester(focus)
      .semantics { if (isError) error(words.error) },
    label = FieldLabel(words.label, words.spokenLabel),
  )
}
