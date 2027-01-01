package dev.marzahn.tabs.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimeGroupHeader(
  title: String,
  hasDueDose: Boolean,
  duePillText: String,
  modifier: Modifier = Modifier,
  dueTitleStyle: TextStyle = MaterialTheme.typography.titleMediumEmphasized,
  gapAbove: Dp = TabsTheme.spacing.extraExtraLarge,
) {
  val spacing = TabsTheme.spacing
  val motion = MaterialTheme.motionScheme
  val growth by animateFloatAsState(if (hasDueDose) 1f else 0f, motion.defaultSpatialSpec())
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = gapAbove, bottom = spacing.small),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      modifier = Modifier.weight(1f, fill = false),
      style = lerp(MaterialTheme.typography.titleMediumEmphasized, dueTitleStyle, growth).tabularFigures(),
      color = MaterialTheme.colorScheme.onSurface,
    )
    AnimatedVisibility(
      visible = hasDueDose,
      modifier = Modifier.padding(start = spacing.medium),
      enter = fadeIn(motion.defaultEffectsSpec()),
      exit = fadeOut(motion.defaultEffectsSpec()),
    ) {
      DuePill(duePillText)
    }
  }
}

@Composable
private fun DuePill(text: String) {
  val spacing = TabsTheme.spacing
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.padding(horizontal = spacing.medium, vertical = spacing.extraSmall),
    )
  }
}

@Suppress("LongParameterList")
@Composable
internal fun DoseRowCard(
  text: RowText,
  mark: DoseMark,
  status: RowStatus?,
  shape: CornerBasedShape,
  interaction: RowInteraction,
  colors: ListItemColors = segmentedRowColors(),
) {
  val isStatusStacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  val statusChange = updateTransition(status, label = "status")
  val isStatusAtTheEnd = !isStatusStacked && statusChange.isShowingStatus
  SegmentedRow(
    text = text,
    shape = shape,
    leadingIcon = { DoseStatusIcon(mark) },
    interaction = interaction,
    colors = colors,
    labelStyle = doseNameStyle(mark),
    belowSubtitle = { if (isStatusStacked) statusChange.MovingRowStatus(Alignment.TopStart) },
    trailing = if (isStatusAtTheEnd) ({ statusChange.MovingRowStatus(Alignment.CenterEnd) }) else null,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
@ReadOnlyComposable
internal fun doseNameStyle(mark: DoseMark): TextStyle =
  if (mark == DoseMark.Due) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.bodyLarge

@Composable
internal fun RowScope.LabelledRowText(
  label: String,
  labelMaxLines: Int = 2,
  labelStyle: TextStyle = MaterialTheme.typography.bodyLarge,
  belowLabel: @Composable () -> Unit,
) {
  Spacer(modifier = Modifier.width(TabsTheme.spacing.large))
  Column(modifier = Modifier.weight(1f)) {
    RowLabel(label, labelMaxLines, style = labelStyle)
    belowLabel()
  }
}

@Composable
internal fun RowLabel(
  text: String,
  maxLines: Int = 2,
  color: Color = MaterialTheme.colorScheme.onSurface,
  style: TextStyle = MaterialTheme.typography.bodyLarge,
) {
  Text(
    text = text,
    style = style,
    color = color,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
  )
}
