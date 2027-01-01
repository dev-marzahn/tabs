package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import dev.marzahn.tabs.ui.navigation.MovingSteps
import dev.marzahn.tabs.ui.navigation.untouchableWhile

@Composable
internal fun <P : Comparable<P>> ColumnScope.MovingPages(
  content: HistoryUiState.Content,
  pageOf: (HistoryUiState.Content) -> P,
  bar: NestedScrollConnection,
  page: @Composable (HistoryUiState.Content, NestedScrollConnection) -> Unit,
) = MovingSteps(content, pageOf, Modifier.weight(1f).fillMaxWidth(), keyOf = pageOf) { shown ->
  val isLeaving = pageOf(shown) != pageOf(content)
  key(timesCalledBack(isLeaving)) {
    Box(Modifier.untouchableWhile(isLeaving), propagateMinConstraints = true) {
      page(shown, if (isLeaving) BarLeftAlone else bar)
    }
  }
}

private object BarLeftAlone : NestedScrollConnection

@Composable
private fun timesCalledBack(isLeaving: Boolean): Int {
  var times by rememberSaveable { mutableIntStateOf(0) }
  if (isLeaving) {
    DisposableEffect(Unit) {
      onDispose { times++ }
    }
  }
  return times
}
