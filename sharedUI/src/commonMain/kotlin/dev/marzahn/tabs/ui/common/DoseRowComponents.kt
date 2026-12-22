package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_check
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.resources.ic_home_minus
import dev.marzahn.tabs.ui.resources.ic_home_pill
import dev.marzahn.tabs.ui.resources.ic_home_pill_outline
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private const val DASH_LENGTH_PX = 8f
private const val DASH_GAP_PX = 6f
private val MISSED_GLYPH_SIZE = 22.dp

sealed interface DoseDisplayState {
  data object Coming : DoseDisplayState
  data object Due : DoseDisplayState
  data object Missed : DoseDisplayState
  data object Skipped : DoseDisplayState
  data class Taken(
    val takenAt: LocalDateTime,
    val recordedAfterMissed: Boolean = false,
  ) : DoseDisplayState
}

@Composable
internal fun TimeGroupHeader(
  title: String,
  hasDueDose: Boolean,
  duePillText: String,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = spacing.extraLarge, bottom = spacing.small),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall.tabularFigures(),
      color = MaterialTheme.colorScheme.onSurface,
    )
    if (hasDueDose) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      ) {
        Text(
          text = duePillText,
          style = MaterialTheme.typography.labelMedium,
          modifier = Modifier.padding(horizontal = spacing.medium, vertical = spacing.extraSmall),
        )
      }
    }
  }
}

@Suppress("LongParameterList")
@Composable
internal fun DoseRowCard(
  label: String,
  subtitle: String,
  description: String,
  shape: Shape,
  leadingIcon: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  subtitleMaxLines: Int = 2,
  tabularSubtitle: Boolean = false,
  onClick: (() -> Unit)? = null,
  trailingStatus: @Composable (Modifier) -> Unit = {},
) {
  val clickModifier = if (onClick != null) {
    Modifier.clickable(role = Role.Button, onClick = onClick)
  } else {
    Modifier
  }
  val stackStatus = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  val currentStatus = rememberUpdatedState(trailingStatus)
  val status = remember { movableContentOf<Modifier> { placement -> currentStatus.value(placement) } }
  MedicationRowCard(
    label = label,
    subtitle = subtitle,
    shape = shape,
    leadingIcon = leadingIcon,
    subtitleMaxLines = subtitleMaxLines,
    tabularSubtitle = tabularSubtitle,
    modifier = modifier
      .fillMaxWidth()
      .clip(shape)
      .semantics(mergeDescendants = true) { contentDescription = description }
      .then(clickModifier),
    belowSubtitle = { if (stackStatus) status(Modifier) },
    trailing = { if (!stackStatus) status(Modifier.padding(start = TabsTheme.spacing.medium)) },
  )
}

@Suppress("LongParameterList")
@Composable
internal fun MedicationRowCard(
  label: String,
  subtitle: String,
  shape: Shape,
  leadingIcon: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  subtitleMaxLines: Int = 2,
  tabularSubtitle: Boolean = false,
  labelColor: Color = MaterialTheme.colorScheme.onSurface,
  labelMaxLines: Int = 2,
  belowSubtitle: @Composable () -> Unit = {},
  trailing: @Composable () -> Unit = {},
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val subtitleStyle = if (tabularSubtitle) {
    MaterialTheme.typography.bodyMedium.tabularFigures()
  } else {
    MaterialTheme.typography.bodyMedium
  }
  Surface(
    modifier = modifier,
    shape = shape,
    color = TabsTheme.colors.rowContainer,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = sizes.rowMinHeight)
        .padding(horizontal = spacing.large, vertical = spacing.medium),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      leadingIcon()
      LabelledRowText(label, labelMaxLines, labelColor) {
        Text(
          text = subtitle,
          style = subtitleStyle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = subtitleMaxLines,
          overflow = TextOverflow.Ellipsis,
        )
        belowSubtitle()
      }
      trailing()
    }
  }
}

@Composable
internal fun RowScope.LabelledRowText(
  label: String,
  labelMaxLines: Int = 2,
  labelColor: Color = MaterialTheme.colorScheme.onSurface,
  belowLabel: @Composable () -> Unit,
) {
  Spacer(modifier = Modifier.width(TabsTheme.spacing.large))
  Column(modifier = Modifier.weight(1f)) {
    RowLabel(label, labelMaxLines, labelColor)
    belowLabel()
  }
}

@Composable
internal fun RowLabel(
  text: String,
  maxLines: Int = 2,
  color: Color = MaterialTheme.colorScheme.onSurface,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodyLarge,
    color = color,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
  )
}

@Composable
internal fun DoseStatusIcon(state: DoseDisplayState) {
  when (state) {
    DoseDisplayState.Due -> FilledStatusCircle(
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      icon = Res.drawable.ic_home_pill,
    )
    is DoseDisplayState.Taken -> FilledStatusCircle(
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      icon = Res.drawable.ic_home_check,
    )
    DoseDisplayState.Skipped -> SkippedStatusIcon()
    DoseDisplayState.Missed -> MissedStatusIcon()
    DoseDisplayState.Coming -> FilledStatusCircle(
      containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      icon = Res.drawable.ic_home_pill_outline,
    )
  }
}

@Composable
internal fun FilledStatusCircle(
  containerColor: Color,
  contentColor: Color,
  icon: DrawableResource,
) {
  val sizes = TabsTheme.sizes
  Box(
    modifier = Modifier
      .size(sizes.statusIcon)
      .clip(CircleShape)
      .background(containerColor),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(sizes.statusGlyph),
    )
  }
}

@Composable
private fun MissedStatusIcon() {
  val sizes = TabsTheme.sizes
  Box(
    modifier = Modifier
      .size(sizes.statusIcon)
      .border(
        width = sizes.skippedStrokeWidth,
        color = MaterialTheme.colorScheme.outline,
        shape = CircleShape,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(Res.drawable.ic_home_clock),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(MISSED_GLYPH_SIZE),
    )
  }
}

@Composable
private fun SkippedStatusIcon() {
  val sizes = TabsTheme.sizes
  val outlineColor = MaterialTheme.colorScheme.outline
  val strokeWidth = sizes.skippedStrokeWidth
  Box(
    modifier = Modifier.size(sizes.statusIcon),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokePx = strokeWidth.toPx()
      drawCircle(
        color = outlineColor,
        radius = (size.minDimension - strokePx) / 2f,
        style = Stroke(
          width = strokePx,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_LENGTH_PX, DASH_GAP_PX), 0f),
        ),
      )
    }
    Icon(
      painter = painterResource(Res.drawable.ic_home_minus),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(sizes.statusGlyph),
    )
  }
}
