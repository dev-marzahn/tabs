package dev.marzahn.tabs.ui.stock

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.logic.model.formatStockQuantity
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.SegmentedRows
import dev.marzahn.tabs.ui.common.SingleRowCard
import dev.marzahn.tabs.ui.common.TooltipIconButton
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatLongDate
import dev.marzahn.tabs.ui.common.formatShortDate
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_addmed_add
import dev.marzahn.tabs.ui.resources.ic_addmed_delete
import dev.marzahn.tabs.ui.resources.stock_refill_added_at
import dev.marzahn.tabs.ui.resources.stock_refill_remove
import dev.marzahn.tabs.ui.resources.stock_refill_remove_dialog_body
import dev.marzahn.tabs.ui.resources.stock_refill_remove_dialog_body_excess
import dev.marzahn.tabs.ui.resources.stock_refill_remove_dialog_body_none_left
import dev.marzahn.tabs.ui.resources.stock_refill_remove_spoken
import dev.marzahn.tabs.ui.resources.stock_refill_spoken
import dev.marzahn.tabs.ui.resources.stock_refills_none
import dev.marzahn.tabs.ui.resources.stock_refills_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StockRefills(content: StockUiState.Content, onRemove: (AddedRefill) -> Unit) {
  val refills = content.refillsNewestFirst
  FormSection(stringResource(Res.string.stock_refills_title), spacing = TabsTheme.spacing.small) {
    if (refills.isEmpty()) {
      StockDetail(stringResource(Res.string.stock_refills_none))
    } else {
      SegmentedRows {
        refills.forEachIndexed { index, added ->
          RefillRow(
            added = added,
            unit = content.medication.unit,
            shape = segmentedItemShape(index, refills.size),
            canRemove = content.canChange,
            onRemove = { onRemove(added) },
          )
        }
      }
    }
  }
}

@Composable
private fun RefillRow(added: AddedRefill, unit: String, shape: Shape, canRemove: Boolean, onRemove: () -> Unit) {
  val quantity = formatAmountWithUnit(added.refill.quantity, unit)
  val date = added.addedAt.date
  val time = added.formatTime()
  val spoken = stringResource(Res.string.stock_refill_spoken, quantity, formatLongDate(date), time)
  SingleRowCard(
    label = quantity,
    subtitle = stringResource(Res.string.stock_refill_added_at, formatShortDate(date), time),
    icon = Res.drawable.ic_addmed_add,
    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
    shape = shape,
  ) {
    TooltipIconButton(
      icon = Res.drawable.ic_addmed_delete,
      tooltip = stringResource(Res.string.stock_refill_remove),
      onClick = onRemove,
      spokenLabel = stringResource(Res.string.stock_refill_remove_spoken, quantity),
      enabled = canRemove,
      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
internal fun formatRefillRemoval(added: AddedRefill, content: StockUiState.Content): String {
  val unit = content.medication.unit
  val quantity = formatAmountWithUnit(added.refill.quantity, unit)
  val date = formatShortDate(added.addedAt.date)
  val time = added.formatTime()
  val before = content.stock.level
  val after = content.stock.levelWithout(added.refill)
  return when {
    after is StockLevel.TakenBeyondCount -> stringResource(
      Res.string.stock_refill_remove_dialog_body_excess,
      quantity,
      date,
      time,
      formatStockQuantity(after.excess, unit),
    )
    before is StockLevel.Left && after is StockLevel.Left -> stringResource(
      Res.string.stock_refill_remove_dialog_body,
      quantity,
      date,
      time,
      formatStockQuantity(before.quantity, unit),
      formatStockQuantity(after.quantity, unit),
    )
    else -> stringResource(Res.string.stock_refill_remove_dialog_body_none_left, quantity, date, time)
  }
}

@Composable
private fun AddedRefill.formatTime(): String = formatClockTime(addedAt.time, rememberIs24HourFormat())
