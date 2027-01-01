package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.logic.model.formatStockNumber
import dev.marzahn.tabs.logic.model.formatStockQuantity
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.ui.common.FactRow
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.TypingPause
import dev.marzahn.tabs.ui.common.rememberMovingSegmentShape
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_refill_less_excess
import dev.marzahn.tabs.ui.resources.add_refill_less_part_of_excess
import dev.marzahn.tabs.ui.resources.add_refill_stock_after
import dev.marzahn.tabs.ui.resources.add_refill_stock_now
import dev.marzahn.tabs.ui.resources.add_refill_stock_spoken
import dev.marzahn.tabs.ui.resources.add_refill_stock_with_detail_spoken
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

private data class StockFact(val label: String, val value: String, val detail: String?, val spoken: String)

@Composable
internal fun RefillFacts(
  unit: String,
  currentLevel: StockLevel,
  afterRefill: RefillPreview?,
  modifier: Modifier = Modifier,
) {
  val excess = currentLevel as? StockLevel.TakenBeyondCount
  val now = stockFact(
    label = stringResource(Res.string.add_refill_stock_now),
    level = currentLevel,
    unit = unit,
    detail = excess?.let { formatStockExcess(it, unit) },
  )
  val after = afterRefill?.let { preview ->
    stockFact(
      label = stringResource(Res.string.add_refill_stock_after),
      level = preview.level,
      unit = unit,
      detail = excess?.let { formatLessExcess(preview, it, unit) },
    )
  }
  Column(modifier) {
    StockFactRow(now, segmentedItemShape(index = 0, count = if (after == null) 1 else 2))
    FormPart(shown = after, keyOf = { it.label }) {
      StockFactRow(it, segmentedItemShape(index = 1, count = 2), Modifier.padding(top = TabsTheme.spacing.hairline))
    }
  }
  AnnounceOnceTypingPauses(after?.spoken)
}

@Composable
private fun StockFactRow(fact: StockFact, shape: CornerBasedShape, modifier: Modifier = Modifier) = FactRow(
  label = fact.label,
  value = fact.value,
  shape = rememberMovingSegmentShape(shape),
  modifier = modifier.semantics { contentDescription = fact.spoken },
  detail = fact.detail,
)

@Composable
private fun stockFact(label: String, level: StockLevel, unit: String, detail: String?): StockFact {
  val spokenLevel = formatStockLeft(level, unit, StockWording.Spoken)
  return StockFact(
    label = label,
    value = formatStockLeft(level, unit),
    detail = detail,
    spoken = if (detail == null) {
      stringResource(Res.string.add_refill_stock_spoken, label, spokenLevel)
    } else {
      stringResource(Res.string.add_refill_stock_with_detail_spoken, label, spokenLevel, detail)
    },
  )
}

@Composable
private fun formatLessExcess(preview: RefillPreview, before: StockLevel.TakenBeyondCount, unit: String): String {
  val added = formatAmountWithUnit(preview.quantity, unit)
  val excess = formatStockQuantity(before.excess, unit)
  val stillBeyond = preview.level as? StockLevel.TakenBeyondCount
    ?: return stringResource(Res.string.add_refill_less_excess, added, excess)
  return stringResource(
    Res.string.add_refill_less_part_of_excess,
    added,
    formatStockNumber(StockQuantity.of(preview.quantity), unit),
    excess,
    formatStockQuantity(stillBeyond.excess, unit),
  )
}

@Composable
private fun AnnounceOnceTypingPauses(text: String?) {
  val screenReader = rememberScreenReader()
  val current by rememberUpdatedState(text)
  LaunchedEffect(screenReader) {
    snapshotFlow { current }.drop(1).collectLatest { changed ->
      delay(TypingPause)
      changed?.let(screenReader::announce)
    }
  }
}
