package dev.marzahn.tabs.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Transition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_status_missed
import dev.marzahn.tabs.ui.resources.common_status_skipped
import dev.marzahn.tabs.ui.resources.common_status_taken
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

internal data class RowStatus(val mark: DoseMark, val text: String)

@Composable
internal fun rowStatusOf(state: DoseDisplayState, formatTakenAt: (LocalDateTime) -> String): RowStatus? =
  when (state) {
    DoseDisplayState.Due, DoseDisplayState.Coming -> null
    is DoseDisplayState.Taken -> takenRowStatus(formatTakenAt(state.takenAt))
    DoseDisplayState.Skipped -> RowStatus(DoseMark.Skipped, stringResource(Res.string.common_status_skipped))
    DoseDisplayState.Missed -> RowStatus(DoseMark.Missed, stringResource(Res.string.common_status_missed))
  }

@Composable
internal fun takenRowStatus(takenAt: String): RowStatus =
  RowStatus(DoseMark.Taken, stringResource(Res.string.common_status_taken, takenAt))

internal val Transition<RowStatus?>.isShowingStatus: Boolean
  get() = currentState != null || targetState != null

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Transition<RowStatus?>.MovingRowStatus(
  contentAlignment: Alignment,
  modifier: Modifier = Modifier,
  contentKey: (RowStatus?) -> Any? = { it?.mark },
) {
  val motion = MaterialTheme.motionScheme
  val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
  AnimatedContent(
    modifier = modifier,
    transitionSpec = { motion.statusChange(towardsEnd) },
    contentAlignment = contentAlignment,
    contentKey = contentKey,
  ) { shown ->
    if (shown != null) AnswerLabel(shown.text, isTaken = shown.mark == DoseMark.Taken)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun MotionScheme.statusChange(towardsEnd: Int): ContentTransform {
  val comes = slideInHorizontally(defaultSpatialPixelSpec()) { width -> towardsEnd * width / 2 } +
    fadeIn(defaultEffectsSpec())
  val goes = slideOutHorizontally(defaultSpatialPixelSpec()) { width -> towardsEnd * width / 2 } +
    fadeOut(defaultEffectsSpec())
  return ContentTransform(comes, goes, sizeTransform = defaultSpatialSizeTransform())
}

@Composable
internal fun AnswerLabel(text: String, isTaken: Boolean, modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val style = MaterialTheme.typography.labelMedium
  Text(
    text = text,
    color = if (isTaken) colors.secondary else colors.onSurfaceVariant,
    style = if (isTaken) style.tabularFigures() else style,
    modifier = modifier,
  )
}
