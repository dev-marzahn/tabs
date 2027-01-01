package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.theme.TabsTheme

private val SmallestReadableSize = 1.dp

internal data class FieldLabel(val text: String, val spoken: String? = null)

internal data class FieldSupport(val text: String, val isError: Boolean, val isAnnounced: Boolean = false)

internal fun fieldSupport(error: String?, help: String? = null): FieldSupport? =
  (error ?: help)?.let { FieldSupport(it, isError = error != null) }

internal sealed interface FieldEnd {
  data class Measure(val unit: String) : FieldEnd
  data class Icon(val content: @Composable () -> Unit) : FieldEnd
}

@Suppress("LongParameterList")
@Composable
internal fun FormTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: FieldLabel,
  modifier: Modifier = Modifier,
  support: FieldSupport? = null,
  isError: Boolean = support?.isError == true,
  end: FieldEnd? = null,
  suffix: String? = null,
  enabled: Boolean = true,
  readOnly: Boolean = false,
  maxLines: Int = 1,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  textStyle: TextStyle = LocalTextStyle.current,
  colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
  interactionSource: MutableInteractionSource? = null,
) = BoxWithConstraints(Modifier.staysInViewWhileFocused().fillMaxWidth()) {
  val spacing = TabsTheme.spacing
  val unit = (end as? FieldEnd.Measure)?.unit
  val room = fieldRoom(label, unit, maxWidth)
  val unitBelow = unit?.takeIf { !room.isUnitInField }
  val belowBorder = Modifier.padding(horizontal = spacing.large).clearAndSetSemantics {}
  val wordsOutside: @Composable () -> Unit = {
    if (!room.isLabelInBorder) UnseenWords { speak(label) }
    if (unitBelow != null) UnseenWords { text = AnnotatedString(unitBelow) }
    if (support != null) UnseenSupport(support)
  }
  Column {
    if (!room.isLabelInBorder) HelpText(label.text, belowBorder.padding(bottom = spacing.extraSmall))
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      modifier = modifier.fillMaxWidth(),
      enabled = enabled,
      readOnly = readOnly,
      textStyle = textStyle,
      label = if (!room.isLabelInBorder) null else {
        {
          Row {
            Text(label.text, Modifier.clearAndSetSemantics { speak(label) })
            wordsOutside()
          }
        }
      },
      prefix = if (room.isLabelInBorder) null else ({ Row { wordsOutside() } }),
      trailingIcon = when (end) {
        is FieldEnd.Icon -> end.content
        is FieldEnd.Measure if room.isUnitInField -> ({ UnitText(end.unit, Modifier.padding(end = spacing.large)) })
        else -> null
      },
      suffix = suffix?.let { { Text(it) } },
      isError = isError,
      keyboardOptions = keyboardOptions,
      singleLine = maxLines == 1,
      maxLines = maxLines,
      interactionSource = interactionSource,
      shape = MaterialTheme.shapes.medium,
      colors = colors,
    )
    if (unitBelow != null) UnitText(unitBelow, belowBorder.padding(top = spacing.extraSmall))
    FieldSupportPart(support)
  }
}

@Composable
internal fun FieldSupportPart(support: FieldSupport?) = FormPart(shown = support, keyOf = { it.text }) {
  val belowField = Modifier.padding(top = TabsTheme.spacing.extraSmall).clearAndSetSemantics {}
  FieldSupportingText(it.text, it.isError, belowField)
}

@Composable
internal fun UnseenSupport(support: FieldSupport) = UnseenWords {
  text = AnnotatedString(support.text)
  if (support.isAnnounced) liveRegion = LiveRegionMode.Polite
}

private class FieldRoom(val isLabelInBorder: Boolean, val isUnitInField: Boolean)

@Composable
private fun fieldRoom(label: FieldLabel, unit: String?, fieldWidth: Dp): FieldRoom {
  val typography = MaterialTheme.typography
  val spacing = TabsTheme.spacing
  val widths = rememberLineWidths()
  val textWidth = fieldWidth - spacing.large * 2
  val isLabelInBorder = widths.of(label.text, typography.bodySmall) <= textWidth
  val besideUnit = if (isLabelInBorder) widths.of(label.text, typography.bodyLarge) + spacing.small else spacing.small
  return FieldRoom(
    isLabelInBorder = isLabelInBorder,
    isUnitInField = unit != null && besideUnit + widths.of(unit, typography.bodyLarge) <= textWidth,
  )
}

private fun SemanticsPropertyReceiver.speak(label: FieldLabel) {
  if (label.spoken == null) text = AnnotatedString(label.text) else contentDescription = label.spoken
}

@Composable
private fun UnseenWords(words: SemanticsPropertyReceiver.() -> Unit) =
  Spacer(Modifier.size(SmallestReadableSize).semantics(properties = words))

@Composable
private fun UnitText(unit: String, modifier: Modifier = Modifier) = Text(
  text = unit,
  modifier = modifier,
  style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
)
