package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import dev.marzahn.tabs.logic.stock.LowStock
import dev.marzahn.tabs.ui.common.ItemUnderScreenReader
import dev.marzahn.tabs.ui.common.awaitScreenReaderLeaves
import dev.marzahn.tabs.ui.common.rememberFindItemUnderScreenReader

private const val MOST_ROWS_SHOWN_AT_ONCE = 4
private const val ROWS_ABOVE_FOLD = 3

internal class LowStockRow(val lowStock: LowStock, val textModifier: Modifier)

internal class LowStockRows(
  val total: Int,
  val shown: List<LowStockRow>,
  val namedBelow: List<LowStock>,
  val onShowAll: () -> Unit,
)

private class ShowAllTap(val button: ItemUnderScreenReader?)

@Composable
internal fun lowStockRows(
  lowStocks: List<LowStock>,
  findItemUnderScreenReader: () -> ItemUnderScreenReader? = rememberFindItemUnderScreenReader(),
): LowStockRows {
  var showsAll by retain { mutableStateOf(false) }
  var tap by remember { mutableStateOf<ShowAllTap?>(null) }
  val firstRevealed = remember { FocusRequester() }
  tap?.let { current ->
    LaunchedEffect(current) {
      firstRevealed.requestFocusOnceReported()
      current.button?.awaitScreenReaderLeaves()
      tap = null
    }
  }
  val belowFold = if (lowStocks.size > MOST_ROWS_SHOWN_AT_ONCE) lowStocks.drop(ROWS_ABOVE_FOLD) else emptyList()
  val shown = if (showsAll) lowStocks else lowStocks - belowFold.toSet()
  return LowStockRows(
    total = lowStocks.size,
    shown = shown.mapIndexed { index, lowStock ->
      val isFirstRevealed = showsAll && index == ROWS_ABOVE_FOLD
      LowStockRow(lowStock, if (isFirstRevealed) Modifier.focusableNextItem(firstRevealed) else Modifier)
    },
    namedBelow = belowFold.takeIf { !showsAll || tap?.button != null }.orEmpty(),
    onShowAll = {
      if (!showsAll) {
        tap = ShowAllTap(findItemUnderScreenReader())
        showsAll = true
      }
    },
  )
}
