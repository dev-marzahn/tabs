package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.marzahn.tabs.logic.model.MedicationAdherence
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.TABULAR_FIGURES
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_adherence_cd_card
import dev.marzahn.tabs.ui.resources.history_adherence_cd_empty_card
import dev.marzahn.tabs.ui.resources.history_adherence_cd_period_nothing
import dev.marzahn.tabs.ui.resources.history_adherence_cd_period_with_rest
import dev.marzahn.tabs.ui.resources.history_adherence_empty_body
import dev.marzahn.tabs.ui.resources.history_adherence_empty_title
import dev.marzahn.tabs.ui.resources.history_adherence_intro
import dev.marzahn.tabs.ui.resources.history_adherence_last_30_days
import dev.marzahn.tabs.ui.resources.history_adherence_last_7_days
import dev.marzahn.tabs.ui.resources.history_adherence_missed_count
import dev.marzahn.tabs.ui.resources.history_adherence_nothing_card
import dev.marzahn.tabs.ui.resources.history_adherence_nothing_period
import dev.marzahn.tabs.ui.resources.history_adherence_skipped_and_missed
import dev.marzahn.tabs.ui.resources.history_adherence_skipped_count
import dev.marzahn.tabs.ui.resources.history_adherence_taken_of
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HistoryAdherenceTab(
  items: List<HistoryAdherenceItem>,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) {
    HistoryEmptyState(
      title = stringResource(Res.string.history_adherence_empty_title),
      body = stringResource(Res.string.history_adherence_empty_body),
      modifier = modifier.fillMaxSize(),
    )
    return
  }

  val spacing = TabsTheme.spacing
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(
      start = spacing.screenMargin,
      end = spacing.screenMargin,
      top = spacing.large,
      bottom = spacing.extraExtraLarge,
    ),
  ) {
    item(key = "adherence_intro") {
      Text(
        text = stringResource(Res.string.history_adherence_intro),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = spacing.large),
      )
    }
    itemsIndexed(
      items = items,
      key = { _, item -> "adherence:${item.medication.id}" },
    ) { index, item ->
      val shape = segmentedItemShape(index = index, count = items.size)
      val cardModifier = if (index < items.lastIndex) {
        Modifier.padding(bottom = spacing.hairline)
      } else {
        Modifier
      }
      AdherenceCard(
        item = item,
        shape = shape,
        modifier = cardModifier,
      )
    }
  }
}

@Composable
private fun AdherenceCard(
  item: HistoryAdherenceItem,
  shape: Shape,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val label = item.medication.displayLabel()
  val description = adherenceCardContentDescription(label, item)

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .semantics(mergeDescendants = true) { contentDescription = description },
    shape = shape,
    color = TabsTheme.colors.rowContainer,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(spacing.large),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!item.hasAnyCountable) {
        Spacer(modifier = Modifier.height(spacing.small))
        Text(
          text = stringResource(Res.string.history_adherence_nothing_card),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Spacer(modifier = Modifier.height(spacing.medium))
        AdherencePeriods(item = item)
      }
    }
  }
}

@Composable
private fun AdherencePeriods(item: HistoryAdherenceItem) {
  val spacing = TabsTheme.spacing
  val stackPeriods = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  if (stackPeriods) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
      AdherencePeriodColumn(
        periodLabel = stringResource(Res.string.history_adherence_last_7_days),
        adherence = item.last7Days,
        modifier = Modifier.fillMaxWidth(),
      )
      AdherencePeriodColumn(
        periodLabel = stringResource(Res.string.history_adherence_last_30_days),
        adherence = item.last30Days,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  } else {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(spacing.large),
    ) {
      AdherencePeriodColumn(
        periodLabel = stringResource(Res.string.history_adherence_last_7_days),
        adherence = item.last7Days,
        modifier = Modifier.weight(1f),
      )
      AdherencePeriodColumn(
        periodLabel = stringResource(Res.string.history_adherence_last_30_days),
        adherence = item.last30Days,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun AdherencePeriodColumn(
  periodLabel: String,
  adherence: MedicationAdherence,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val restText = adherenceRestText(adherence)
  Column(modifier = modifier) {
    Text(
      text = periodLabel,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(spacing.extraSmall))
    if (adherence.countable == 0) {
      Text(
        text = stringResource(Res.string.history_adherence_nothing_period),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      Text(
        text = stringResource(Res.string.history_adherence_taken_of, adherence.taken, adherence.countable),
        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (restText != null) {
        Spacer(modifier = Modifier.height(spacing.hairline))
        Text(
          text = restText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun adherenceRestText(adherence: MedicationAdherence): String? =
  when {
    adherence.skipped > 0 && adherence.missed > 0 ->
      stringResource(Res.string.history_adherence_skipped_and_missed, adherence.skipped, adherence.missed)
    adherence.skipped > 0 ->
      stringResource(Res.string.history_adherence_skipped_count, adherence.skipped)
    adherence.missed > 0 ->
      stringResource(Res.string.history_adherence_missed_count, adherence.missed)
    else -> null
  }

@Composable
private fun adherenceCardContentDescription(
  label: String,
  item: HistoryAdherenceItem,
): String {
  if (!item.hasAnyCountable) {
    return stringResource(Res.string.history_adherence_cd_empty_card, label)
  }
  val part7 = adherencePeriodDescription(item.last7Days)
  val part30 = adherencePeriodDescription(item.last30Days)
  return stringResource(Res.string.history_adherence_cd_card, label, part7, part30)
}

@Composable
private fun adherencePeriodDescription(adherence: MedicationAdherence): String {
  if (adherence.countable == 0) {
    return stringResource(Res.string.history_adherence_cd_period_nothing)
  }
  val takenText = stringResource(Res.string.history_adherence_taken_of, adherence.taken, adherence.countable)
  val restText = adherenceRestText(adherence)
  return if (restText == null) {
    takenText
  } else {
    stringResource(Res.string.history_adherence_cd_period_with_rest, takenText, restText)
  }
}
