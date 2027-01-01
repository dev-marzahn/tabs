package dev.marzahn.tabs.ui.dose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.createChildTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.DoseStatusIcon
import dev.marzahn.tabs.ui.common.LabelledRowText
import dev.marzahn.tabs.ui.common.MovingRowStatus
import dev.marzahn.tabs.ui.common.RowStatus
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.SkipTakeButtons
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.defaultSpatialSizeSpec
import dev.marzahn.tabs.ui.common.doseNameStyle
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.mark
import dev.marzahn.tabs.ui.common.rememberMovingSegmentShape
import dev.marzahn.tabs.ui.common.rowStatusOf
import dev.marzahn.tabs.ui.navigation.untouchableWhile
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_row_cd_due
import dev.marzahn.tabs.ui.resources.dose_answer_row_cd_skipped
import dev.marzahn.tabs.ui.resources.dose_answer_row_cd_taken
import dev.marzahn.tabs.ui.resources.ic_dose_check
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

private val IsAnswered = { status: RowStatus? -> status != null }

private val DoseItemAnswer.displayState: DoseDisplayState
  get() = when (this) {
    DoseItemAnswer.Unanswered -> DoseDisplayState.Due
    is DoseItemAnswer.Taken -> DoseDisplayState.Taken(takenAt)
    DoseItemAnswer.Skipped -> DoseDisplayState.Skipped
  }

@Composable
internal fun DoseAnswerRow(
  row: Transition<DoseAnswerItem>,
  shape: CornerBasedShape,
  is24Hour: Boolean,
  onToggleExpand: () -> Unit,
  onEditAmount: () -> Unit,
  onSkip: () -> Unit,
  onTake: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val item = row.targetState
  val presses = remember { MutableInteractionSource() }
  val toggle = if (item.answer is DoseItemAnswer.Unanswered) {
    Modifier
  } else {
    Modifier.clickable(presses, ripple(), onClick = onToggleExpand)
  }
  Surface(
    shape = rememberMovingSegmentShape(shape, presses),
    color = TabsTheme.colors.rowContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .heightIn(min = TabsTheme.sizes.rowMinHeight)
        .then(toggle)
        .padding(vertical = spacing.medium, horizontal = spacing.large),
    ) {
      row.Header(is24Hour, onEditAmount)
      row.FoldingButtons {
        SkipTakeButtons(onSkip, onTake, takeStyle = TabsButtonStyle.Tonal, takeIcon = Res.drawable.ic_dose_check)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Transition<DoseAnswerItem>.FoldingButtons(buttons: @Composable () -> Unit) {
  val motion = MaterialTheme.motionScheme
  AnimatedVisibility(
    visible = { it.offersAnswers },
    enter = expandVertically(motion.defaultSpatialSizeSpec(), expandFrom = Alignment.Top) +
      fadeIn(motion.defaultEffectsSpec()),
    exit = shrinkVertically(motion.defaultSpatialSizeSpec(), shrinkTowards = Alignment.Top) +
      fadeOut(motion.defaultEffectsSpec()),
  ) {
    Box(
      Modifier
        .untouchableWhile(!targetState.offersAnswers)
        .padding(top = TabsTheme.spacing.medium),
    ) { buttons() }
  }
}

@OptIn(ExperimentalTransitionApi::class)
@Composable
private fun Transition<DoseAnswerItem>.Header(is24Hour: Boolean, onEditAmount: () -> Unit) {
  val item = targetState
  val amountText = formatAmountWithUnit(item.effectiveAmount, item.unit)
  val isStatusStacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  val rowDescription = doseRowAccessibilityDescription(item, amountText, is24Hour)
  val mark = createChildTransition(label = "mark") { it.answer.displayState.mark }
  val status = createChildTransition(label = "status") {
    rowStatusOf(it.answer.displayState) { takenAt -> formatClockTime(takenAt.time, is24Hour) }
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .semantics(mergeDescendants = true) {
        contentDescription = rowDescription
      },
  ) {
    mark.DoseStatusIcon()
    LabelledRowText(item.medicationTitle, labelStyle = doseNameStyle(mark.targetState)) {
      Text(
        text = amountText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = if (item.offersAnswers) Modifier.clickable(onClick = onEditAmount) else Modifier,
      )
      if (isStatusStacked) status.MovingRowStatus(Alignment.TopStart, contentKey = IsAnswered)
    }
    if (!isStatusStacked) {
      status.MovingRowStatus(Alignment.CenterEnd, Modifier.padding(start = TabsTheme.spacing.medium), IsAnswered)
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
    formatClockTime(answer.takenAt.time, is24Hour),
  )
  DoseItemAnswer.Skipped -> stringResource(
    Res.string.dose_answer_row_cd_skipped,
    item.medicationTitle,
    amountText,
  )
}
