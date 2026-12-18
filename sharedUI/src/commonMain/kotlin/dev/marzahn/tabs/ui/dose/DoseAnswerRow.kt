package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_row_cd_due
import dev.marzahn.tabs.ui.resources.dose_answer_row_cd_skipped
import dev.marzahn.tabs.ui.resources.dose_answer_row_cd_taken
import dev.marzahn.tabs.ui.resources.dose_answer_skip
import dev.marzahn.tabs.ui.resources.dose_answer_status_skipped
import dev.marzahn.tabs.ui.resources.dose_answer_status_taken
import dev.marzahn.tabs.ui.resources.dose_answer_take
import dev.marzahn.tabs.ui.resources.ic_dose_check
import dev.marzahn.tabs.ui.resources.ic_dose_pill
import dev.marzahn.tabs.ui.resources.ic_dose_remove
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val STATUS_BADGE_SIZE = 40.dp
private val ROW_ACTION_HEIGHT = 40.dp
private val ROW_MIN_HEIGHT = 72.dp
private val ROW_ACTION_ICON_SIZE = 18.dp
private val STATUS_ICON_SIZE = 20.dp
private val DASHED_STROKE_WIDTH = 1.5.dp
private val DASH_LENGTH = 4.dp

@Composable
internal fun DoseAnswerRow(
  item: DoseAnswerItem,
  shape: Shape,
  is24Hour: Boolean,
  onToggleExpand: () -> Unit,
  onEditAmount: () -> Unit,
  onSkip: () -> Unit,
  onTake: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val showActions = item.answer is DoseItemAnswer.Unanswered || item.isExpanded

  Surface(
    shape = shape,
    color = TabsTheme.colors.rowContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = ROW_MIN_HEIGHT)
        .let { base ->
          if (item.answer !is DoseItemAnswer.Unanswered) {
            base.clickable(onClick = onToggleExpand)
          } else {
            base
          }
        }
        .padding(horizontal = spacing.large, vertical = spacing.medium),
      verticalArrangement = Arrangement.Center,
    ) {
      DoseRowHeader(
        item = item,
        showActions = showActions,
        is24Hour = is24Hour,
        onEditAmount = onEditAmount,
      )
      if (showActions) {
        Spacer(modifier = Modifier.height(spacing.medium))
        DoseRowActions(
          onSkip = onSkip,
          onTake = onTake,
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = STATUS_BADGE_SIZE + spacing.large),
        )
      }
    }
  }
}

@Composable
private fun DoseRowHeader(
  item: DoseAnswerItem,
  showActions: Boolean,
  is24Hour: Boolean,
  onEditAmount: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val amountText = formatAmountWithUnit(item.effectiveAmount, item.unit)
  val rowDescription = doseRowAccessibilityDescription(item, amountText, is24Hour)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .semantics(mergeDescendants = true) {
        contentDescription = rowDescription
      },
  ) {
    DoseStatusBadge(answer = item.answer)
    Spacer(modifier = Modifier.width(spacing.large))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = item.medicationTitle,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = amountText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = if (showActions) {
          Modifier.clickable(onClick = onEditAmount)
        } else {
          Modifier
        },
      )
    }
    DoseTrailingStatus(answer = item.answer, is24Hour = is24Hour)
  }
}

@Composable
private fun DoseStatusBadge(answer: DoseItemAnswer) {
  when (answer) {
    DoseItemAnswer.Unanswered -> FilledStatusBadge(
      containerColor = MaterialTheme.colorScheme.primary,
      iconTint = MaterialTheme.colorScheme.onPrimary,
      icon = Res.drawable.ic_dose_pill,
    )
    is DoseItemAnswer.Taken -> FilledStatusBadge(
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
      icon = Res.drawable.ic_dose_check,
    )
    DoseItemAnswer.Skipped -> SkippedStatusBadge()
  }
}

@Composable
private fun FilledStatusBadge(
  containerColor: Color,
  iconTint: Color,
  icon: DrawableResource,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(STATUS_BADGE_SIZE)
      .clip(CircleShape)
      .background(containerColor),
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      tint = iconTint,
      modifier = Modifier.size(STATUS_ICON_SIZE),
    )
  }
}

@Composable
private fun SkippedStatusBadge() {
  val outlineColor = MaterialTheme.colorScheme.outline
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.size(STATUS_BADGE_SIZE),
  ) {
    Canvas(modifier = Modifier.size(STATUS_BADGE_SIZE)) {
      val dashPx = DASH_LENGTH.toPx()
      val strokePx = DASHED_STROKE_WIDTH.toPx()
      drawCircle(
        color = outlineColor,
        radius = (size.minDimension - strokePx) / 2f,
        style = Stroke(
          width = strokePx,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, dashPx)),
        ),
      )
    }
    Icon(
      painter = painterResource(Res.drawable.ic_dose_remove),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(STATUS_ICON_SIZE),
    )
  }
}

@Composable
private fun DoseTrailingStatus(
  answer: DoseItemAnswer,
  is24Hour: Boolean,
) {
  val spacing = TabsTheme.spacing
  when (answer) {
    DoseItemAnswer.Unanswered -> Unit
    is DoseItemAnswer.Taken -> Text(
      text = stringResource(Res.string.dose_answer_status_taken, formatClockTime(answer.takenAt, is24Hour)),
      style = MaterialTheme.typography.labelMedium.tabularFigures(),
      color = MaterialTheme.colorScheme.secondary,
      modifier = Modifier.padding(start = spacing.small),
    )
    DoseItemAnswer.Skipped -> Text(
      text = stringResource(Res.string.dose_answer_status_skipped),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(start = spacing.small),
    )
  }
}

@Composable
private fun DoseRowActions(
  onSkip: () -> Unit,
  onTake: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small),
    modifier = modifier,
  ) {
    OutlinedButton(
      onClick = onSkip,
      shape = CircleShape,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      contentPadding = PaddingValues(horizontal = TabsTheme.spacing.medium),
      modifier = Modifier
        .weight(1f)
        .defaultMinSize(minHeight = ROW_ACTION_HEIGHT),
    ) {
      Text(
        text = stringResource(Res.string.dose_answer_skip),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    FilledTonalButton(
      onClick = onTake,
      shape = CircleShape,
      colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      ),
      contentPadding = PaddingValues(horizontal = TabsTheme.spacing.medium),
      modifier = Modifier
        .weight(1f)
        .defaultMinSize(minHeight = ROW_ACTION_HEIGHT),
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_dose_check),
        contentDescription = null,
        modifier = Modifier.size(ROW_ACTION_ICON_SIZE),
      )
      Spacer(modifier = Modifier.width(TabsTheme.spacing.small))
      Text(
        text = stringResource(Res.string.dose_answer_take),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun doseRowAccessibilityDescription(
  item: DoseAnswerItem,
  amountText: String,
  is24Hour: Boolean,
): String = when (val answer = item.answer) {
  DoseItemAnswer.Unanswered -> stringResource(
    Res.string.dose_answer_row_cd_due,
    item.medicationTitle,
    amountText,
  )
  is DoseItemAnswer.Taken -> stringResource(
    Res.string.dose_answer_row_cd_taken,
    item.medicationTitle,
    amountText,
    formatClockTime(answer.takenAt, is24Hour),
  )
  DoseItemAnswer.Skipped -> stringResource(
    Res.string.dose_answer_row_cd_skipped,
    item.medicationTitle,
    amountText,
  )
}
