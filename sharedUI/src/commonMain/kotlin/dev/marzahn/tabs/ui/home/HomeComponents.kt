package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_dose_cd_coming
import dev.marzahn.tabs.ui.resources.home_dose_cd_due
import dev.marzahn.tabs.ui.resources.home_dose_cd_skipped
import dev.marzahn.tabs.ui.resources.home_dose_cd_taken
import dev.marzahn.tabs.ui.resources.home_group_due_pill
import dev.marzahn.tabs.ui.resources.home_group_yesterday
import dev.marzahn.tabs.ui.resources.home_next_cd
import dev.marzahn.tabs.ui.resources.home_next_subtitle
import dev.marzahn.tabs.ui.resources.home_status_skipped
import dev.marzahn.tabs.ui.resources.home_status_taken
import dev.marzahn.tabs.ui.resources.ic_home_check
import dev.marzahn.tabs.ui.resources.ic_home_minus
import dev.marzahn.tabs.ui.resources.ic_home_pill
import dev.marzahn.tabs.ui.resources.ic_home_pill_outline
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val DASH_LENGTH_PX = 8f
private const val DASH_GAP_PX = 6f
private const val TABULAR_FIGURES = "tnum"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun segmentedItemShape(index: Int, count: Int): Shape {
  val outer = MaterialTheme.shapes.largeIncreased
  val inner = MaterialTheme.shapes.extraSmall
  return when {
    count <= 1 -> outer
    index == 0 -> outer.copy(bottomStart = inner.bottomStart, bottomEnd = inner.bottomEnd)
    index == count - 1 -> outer.copy(topStart = inner.topStart, topEnd = inner.topEnd)
    else -> inner
  }
}

@Composable
internal fun DoseGroupHeader(
  group: HomeDoseGroup,
  is24Hour: Boolean,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val timeText = formatClockTime(group.dueAt.time, is24Hour)
  val title = if (group.isYesterday) {
    stringResource(Res.string.home_group_yesterday, timeText)
  } else {
    timeText
  }
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = spacing.extraLarge, bottom = spacing.small),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = TABULAR_FIGURES),
      color = MaterialTheme.colorScheme.onSurface,
    )
    if (group.hasDueDose) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      ) {
        Text(
          text = stringResource(Res.string.home_group_due_pill),
          style = MaterialTheme.typography.labelMedium,
          modifier = Modifier.padding(horizontal = spacing.medium, vertical = spacing.extraSmall),
        )
      }
    }
  }
}

@Composable
internal fun DoseRow(
  item: HomeDoseItem,
  shape: Shape,
  is24Hour: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val label = item.dose.medication.displayLabel()
  val amountText = formatAmountWithUnit(item.dose.amount, item.dose.medication.unit)
  val description = doseContentDescription(label, amountText, item.state, is24Hour)

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(shape)
      .semantics(mergeDescendants = true) { contentDescription = description }
      .clickable(role = Role.Button, onClick = onClick),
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
      DoseStatusIcon(state = item.state)
      Spacer(modifier = Modifier.width(spacing.large))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = amountText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      DoseTrailingStatus(state = item.state, is24Hour = is24Hour)
    }
  }
}

@Composable
private fun DoseTrailingStatus(
  state: HomeDoseState,
  is24Hour: Boolean,
) {
  val spacing = TabsTheme.spacing
  when (state) {
    is HomeDoseState.Taken -> Text(
      text = stringResource(Res.string.home_status_taken, formatClockTime(state.takenAt, is24Hour)),
      style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
      color = MaterialTheme.colorScheme.secondary,
      modifier = Modifier.padding(start = spacing.medium),
    )
    HomeDoseState.Skipped -> Text(
      text = stringResource(Res.string.home_status_skipped),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(start = spacing.medium),
    )
    HomeDoseState.Due, HomeDoseState.Coming -> Unit
  }
}

@Composable
private fun DoseStatusIcon(state: HomeDoseState) {
  when (state) {
    HomeDoseState.Due -> CircleStatusIcon(
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      icon = Res.drawable.ic_home_pill,
    )
    is HomeDoseState.Taken -> CircleStatusIcon(
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      icon = Res.drawable.ic_home_check,
    )
    HomeDoseState.Skipped -> SkippedStatusIcon()
    HomeDoseState.Coming -> CircleStatusIcon(
      containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      icon = Res.drawable.ic_home_pill_outline,
    )
  }
}

@Composable
private fun CircleStatusIcon(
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

@Composable
internal fun NextDoseRow(
  item: NextMedicationDose,
  today: LocalDate,
  shape: Shape,
  is24Hour: Boolean,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val label = item.medication.displayLabel()
  val amountText = formatAmountWithUnit(item.amount, item.medication.unit)
  val whenText = formatNextDoseWhen(item.dueAt, today, is24Hour)
  val subtitle = stringResource(Res.string.home_next_subtitle, amountText, whenText)
  val description = stringResource(Res.string.home_next_cd, label, amountText, whenText)

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .semantics(mergeDescendants = true) { contentDescription = description },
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
      CircleStatusIcon(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_home_pill_outline,
      )
      Spacer(modifier = Modifier.width(spacing.large))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun doseContentDescription(
  label: String,
  amountText: String,
  state: HomeDoseState,
  is24Hour: Boolean,
): String =
  when (state) {
    is HomeDoseState.Taken -> stringResource(
      Res.string.home_dose_cd_taken,
      label,
      amountText,
      formatClockTime(state.takenAt, is24Hour),
    )
    HomeDoseState.Skipped -> stringResource(Res.string.home_dose_cd_skipped, label, amountText)
    HomeDoseState.Due -> stringResource(Res.string.home_dose_cd_due, label, amountText)
    HomeDoseState.Coming -> stringResource(Res.string.home_dose_cd_coming, label, amountText)
  }
