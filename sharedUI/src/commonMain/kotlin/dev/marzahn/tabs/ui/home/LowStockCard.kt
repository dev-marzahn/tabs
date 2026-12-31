package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.WarningSurface
import dev.marzahn.tabs.ui.common.countStringResource
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_low_stock_folded
import dev.marzahn.tabs.ui.resources.home_low_stock_folded_spoken
import dev.marzahn.tabs.ui.resources.home_low_stock_name_separator
import dev.marzahn.tabs.ui.resources.home_low_stock_refill
import dev.marzahn.tabs.ui.resources.home_low_stock_refill_spoken
import dev.marzahn.tabs.ui.resources.home_low_stock_row_spoken
import dev.marzahn.tabs.ui.resources.home_low_stock_show_all
import dev.marzahn.tabs.ui.resources.home_low_stock_title_more
import dev.marzahn.tabs.ui.resources.home_low_stock_title_one
import dev.marzahn.tabs.ui.stock.LowStockWording
import dev.marzahn.tabs.ui.stock.formatWhatIsLeft
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LowStockCard(
  rows: LowStockRows,
  onAddRefill: (medicationId: Long) -> Unit,
  modifier: Modifier = Modifier,
  titleModifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  WarningSurface(
    modifier = modifier,
    shape = MaterialTheme.shapes.largeIncreased,
    contentPadding = with(spacing) { PaddingValues(large, large, extraSmall, medium) },
    iconSpacing = spacing.medium,
  ) {
    Column(Modifier, Arrangement.spacedBy(spacing.small)) {
      LowStockTitle(rows.total, titleModifier)
      rows.shown.forEach { row ->
        key(row.lowStock.medication.id) { LowStockMedication(row, onAddRefill) }
      }
      if (rows.namedBelow.isNotEmpty()) FoldedMedications(rows.namedBelow, rows.onShowAll)
    }
  }
}

@Composable
private fun LowStockTitle(total: Int, modifier: Modifier = Modifier) {
  Text(
    text = countStringResource(total, Res.string.home_low_stock_title_one, Res.string.home_low_stock_title_more),
    style = MaterialTheme.typography.titleSmall,
    modifier = modifier
      .padding(end = TabsTheme.spacing.medium, bottom = TabsTheme.spacing.extraSmall)
      .semantics { heading() },
  )
}

@Composable
private fun LowStockMedication(row: LowStockRow, onAddRefill: (medicationId: Long) -> Unit) {
  val label = row.lowStock.medication.displayLabel()
  val spokenLeft = formatWhatIsLeft(row.lowStock, LowStockWording.Spoken)
  LowStockCardRow(
    text = CardText(
      title = label,
      line = formatWhatIsLeft(row.lowStock, LowStockWording.Shown),
      spoken = stringResource(Res.string.home_low_stock_row_spoken, label, spokenLeft),
      modifier = row.textModifier,
    ),
    action = CardAction(
      text = stringResource(Res.string.home_low_stock_refill),
      spoken = stringResource(Res.string.home_low_stock_refill_spoken, label),
      onClick = { onAddRefill(row.lowStock.medication.id) },
    ),
  )
}

@Composable
private fun FoldedMedications(lowStocks: List<LowStock>, onShowAll: () -> Unit) {
  val count = lowStocks.size
  val separator = stringResource(Res.string.home_low_stock_name_separator)
  val names = lowStocks.map { it.medication.displayLabel() }.joinToString(separator)
  val showAll = stringResource(Res.string.home_low_stock_show_all)
  LowStockCardRow(
    text = CardText(
      title = stringResource(Res.string.home_low_stock_folded, count),
      line = names,
      spoken = stringResource(Res.string.home_low_stock_folded_spoken, count, names),
    ),
    action = CardAction(text = showAll, spoken = showAll, onClick = onShowAll),
  )
}

private class CardText(val title: String, val line: String, val spoken: String, val modifier: Modifier = Modifier)

@Composable
private fun LowStockCardRow(text: CardText, action: CardAction) {
  if (LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD) {
    Column {
      CardLines(text, Modifier.padding(end = TabsTheme.spacing.medium).then(text.modifier))
      CardButton(action, Modifier.offset(x = -TabsTheme.spacing.medium))
    }
  } else {
    Row(verticalAlignment = Alignment.CenterVertically) {
      CardLines(text, Modifier.weight(1f).then(text.modifier))
      CardButton(action)
    }
  }
}

@Composable
private fun CardLines(text: CardText, modifier: Modifier = Modifier) {
  Column(modifier.semantics(mergeDescendants = true) { contentDescription = text.spoken }) {
    Text(text.title, style = MaterialTheme.typography.bodyLarge)
    Text(text.line, style = MaterialTheme.typography.bodyMedium.tabularFigures())
  }
}

private class CardAction(val text: String, val spoken: String, val onClick: () -> Unit)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CardButton(action: CardAction, modifier: Modifier = Modifier) {
  TextButton(
    onClick = action.onClick,
    shapes = ButtonDefaults.shapes(),
    modifier = modifier.semantics { contentDescription = action.spoken },
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
    contentPadding = ButtonDefaults.TextButtonContentPadding,
  ) {
    Text(action.text)
  }
}
