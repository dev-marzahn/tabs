package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TwoButtonBar(
  outlinedLabel: StringResource,
  onOutlinedClick: () -> Unit,
  filledLabel: StringResource,
  onFilledClick: () -> Unit,
) {
  val buttonModifier = Modifier.heightIn(min = TabsTheme.sizes.mainButtonHeight)
  Surface(color = MaterialTheme.colorScheme.surface) {
    Layout(
      content = {
        OutlinedButton(
          onClick = onOutlinedClick,
          shape = CircleShape,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
          modifier = buttonModifier,
        ) {
          Text(stringResource(outlinedLabel))
        }
        Button(onClick = onFilledClick, shape = CircleShape, modifier = buttonModifier) {
          Text(stringResource(filledLabel))
        }
      },
      modifier = Modifier
        .navigationBarsPadding()
        .padding(horizontal = TabsTheme.spacing.screenMargin, vertical = TabsTheme.spacing.medium)
        .fillMaxWidth()
        .wrapContentWidth()
        .widthIn(max = TabsTheme.sizes.maxContentWidth),
      measurePolicy = SideBySideOrStacked(gap = TabsTheme.spacing.medium),
    )
  }
}

private data class SideBySideOrStacked(private val gap: Dp) : MeasurePolicy {
  override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
    val (first, last) = measurables
    val width = constraints.maxWidth
    val gapWidth = gap.roundToPx()
    val halfWidth = (width - gapWidth) / 2
    val labelsFitOnOneLine = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= halfWidth }
    val buttonWidth = if (labelsFitOnOneLine) halfWidth else width
    val buttonConstraints = Constraints(minWidth = buttonWidth, maxWidth = buttonWidth)
    val firstButton = first.measure(buttonConstraints)
    val lastButton = last.measure(buttonConstraints)
    return if (labelsFitOnOneLine) {
      layout(width, maxOf(firstButton.height, lastButton.height)) {
        firstButton.placeRelative(0, 0)
        lastButton.placeRelative(halfWidth + gapWidth, 0)
      }
    } else {
      layout(width, firstButton.height + gapWidth + lastButton.height) {
        lastButton.placeRelative(0, 0)
        firstButton.placeRelative(0, lastButton.height + gapWidth)
      }
    }
  }
}
