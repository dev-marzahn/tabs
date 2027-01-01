package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.logic.model.formatStockQuantity
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.ActionIcon
import dev.marzahn.tabs.ui.common.FormPartInTurn
import dev.marzahn.tabs.ui.common.FormPartList
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.RowText
import dev.marzahn.tabs.ui.common.SegmentGap
import dev.marzahn.tabs.ui.common.SegmentedRow
import dev.marzahn.tabs.ui.common.TabsIconButtonStyle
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
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.stringResource

private data class ListedRefill(val added: AddedRefill, val index: Int, val shape: CornerBasedShape)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StockRefills(content: StockUiState.Content, onRemove: (AddedRefill) -> Unit) {
  FormSection(stringResource(Res.string.stock_refills_title)) {
    FormPartInTurn(shown = content.refillsNewestFirst, keyOf = { it.isEmpty() }) { refills ->
      if (refills.isEmpty()) StockDetail(stringResource(Res.string.stock_refills_none))
      FormPartList(
        shown = refills.mapIndexed { index, added ->
          ListedRefill(added, index, segmentedItemShape(index, refills.size))
        },
        keyOf = { it.added.refill.id },
        fadeOut = MaterialTheme.motionScheme.defaultEffectsSpec(),
      ) { (added, index, shape) ->
        Column {
          SegmentGap(index)
          RefillRow(
            added = added,
            unit = content.medication.unit,
            shape = shape,
            canRemove = content.canChange,
            onRemove = { onRemove(added) },
          )
        }
      }
    }
  }
}

@Composable
private fun RefillRow(
  added: AddedRefill,
  unit: String,
  shape: CornerBasedShape,
  canRemove: Boolean,
  onRemove: () -> Unit,
) {
  val quantity = formatAmountWithUnit(added.refill.quantity, unit)
  val date = added.addedAt.date
  val time = added.formatTime()
  val spoken = stringResource(Res.string.stock_refill_spoken, quantity, formatLongDate(date), time)
  SegmentedRow(
    text = RowText(quantity, stringResource(Res.string.stock_refill_added_at, formatShortDate(date), time), spoken),
    shape = shape,
    leadingIcon = { ActionIcon(Res.drawable.ic_addmed_add) },
    trailing = {
      TooltipIconButton(
        icon = Res.drawable.ic_addmed_delete,
        tooltip = stringResource(Res.string.stock_refill_remove),
        onClick = onRemove,
        style = TabsIconButtonStyle.Plain,
        spokenLabel = stringResource(Res.string.stock_refill_remove_spoken, quantity),
        enabled = canRemove,
      )
    },
  )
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
