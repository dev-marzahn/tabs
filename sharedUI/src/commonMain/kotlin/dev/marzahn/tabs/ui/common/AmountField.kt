package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_amount_label
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

private val AmountFieldWidth = 104.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AmountInputRow(
  text: String,
  selectedFraction: AmountFraction?,
  isError: Boolean,
  unit: String,
  amountInputMode: AmountInputMode,
  onAmountChange: (String) -> Unit,
  onFractionToggle: (AmountFraction) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(spacing.small),
    verticalArrangement = Arrangement.spacedBy(spacing.small, Alignment.CenterVertically),
  ) {
    AmountField(
      text = text,
      onAmountChange = onAmountChange,
      amountInputMode = amountInputMode,
      isError = isError,
      modifier = Modifier.width(AmountFieldWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)),
    )

    if (amountInputMode == AmountInputMode.Fractional) {
      FractionChips(selectedFraction, onFractionToggle, Modifier.align(Alignment.CenterVertically))
    }

    if (unit.isNotBlank()) {
      Text(
        text = unit.trim(),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .align(Alignment.CenterVertically)
          .padding(start = spacing.extraSmall),
      )
    }
  }
}

@Composable
internal fun AmountField(
  text: String,
  onAmountChange: (String) -> Unit,
  amountInputMode: AmountInputMode,
  isError: Boolean,
  modifier: Modifier = Modifier,
  label: String = stringResource(Res.string.add_medication_amount_label),
  spokenLabel: String = label,
  unit: String = "",
  unitMaxWidth: Dp = Dp.Unspecified,
  supportingText: (@Composable () -> Unit)? = null,
) {
  OutlinedTextField(
    value = text,
    onValueChange = onAmountChange,
    label = { Text(label, modifier = Modifier.clearAndSetSemantics { contentDescription = spokenLabel }) },
    trailingIcon = if (unit.isEmpty()) null else {
      {
        Text(
          text = unit,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.widthIn(max = unitMaxWidth).padding(end = TabsTheme.spacing.large),
        )
      }
    },
    singleLine = true,
    isError = isError,
    supportingText = supportingText,
    shape = MaterialTheme.shapes.extraSmall,
    keyboardOptions = KeyboardOptions(
      keyboardType = if (amountInputMode == AmountInputMode.Decimal) KeyboardType.Decimal else KeyboardType.Number,
    ),
    modifier = modifier,
  )
}
