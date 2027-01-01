package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.MovingItem
import dev.marzahn.tabs.ui.common.RowGroupHeader
import dev.marzahn.tabs.ui.common.SegmentGap
import dev.marzahn.tabs.ui.common.isAtTop
import dev.marzahn.tabs.ui.common.movingItem
import dev.marzahn.tabs.ui.common.movingItems
import dev.marzahn.tabs.ui.common.screenContentPadding
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.medications_archived_header
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MedicationsList(
  state: MedicationsUiState.Content,
  is24Hour: Boolean,
  actions: MedicationRowActions,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val archivedIds = state.archived.map { it.medication.id }.toSet()
  val movedIds = rememberMovedIds(archivedIds)
  val items = buildList {
    val rows = MedicationRows(state.restoringIds, movedIds, is24Hour, actions)
    medicationItems(state.active, rows)
    if (state.archived.isNotEmpty()) {
      movingItem(key = "archived-header") {
        RowGroupHeader(
          text = stringResource(Res.string.medications_archived_header),
          gapAbove = if (state.active.isEmpty()) 0.dp else TabsTheme.spacing.extraExtraLarge,
        )
      }
    }
    medicationItems(state.archived, rows)
  }
  SideEffect(archivedIds) {
    if (movedIds.isNotEmpty()) listState.stayWhileMoving(rowKey(movedIds.last()))
  }
  LazyColumn(
    state = listState,
    modifier = modifier,
    contentPadding = screenContentPadding(
      top = TabsTheme.spacing.small,
      bottom = TabsTheme.spacing.extraExtraLarge,
    ),
  ) {
    movingItems(items)
  }
}

private class MedicationRows(
  val restoringIds: Set<Long>,
  val movedIds: List<Long>,
  val is24Hour: Boolean,
  val actions: MedicationRowActions,
)

private fun MutableList<MovingItem>.medicationItems(medications: List<MedicationItem>, rows: MedicationRows) =
  medications.forEachIndexed { index, item ->
    val id = item.medication.id
    movingItem(key = rowKey(id), zIndex = rows.movedIds.indexOf(id) + 1f) {
      SegmentGap(index)
      MedicationRow(
        item = item,
        shape = segmentedItemShape(index, medications.size),
        is24Hour = rows.is24Hour,
        isRestoring = id in rows.restoringIds,
        actions = rows.actions,
      )
    }
  }

private fun rowKey(medicationId: Long): String = "medication:$medicationId"

private fun LazyListState.stayWhileMoving(movedKey: String) {
  val firstVisible = layoutInfo.visibleItemsInfo.find { it.index == firstVisibleItemIndex }
  if (isAtTop || firstVisible?.key == movedKey) {
    requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)
  }
}

@Composable
private fun rememberMovedIds(archivedIds: Set<Long>): List<Long> {
  val moves = remember { MovesBetweenGroups(archivedIds) }
  return remember(archivedIds) { moves.changeTo(archivedIds) }
}

private class MovesBetweenGroups(private var archivedIds: Set<Long>) {
  private var movedIds = emptyList<Long>()

  fun changeTo(newArchivedIds: Set<Long>): List<Long> {
    val nowMoved = (newArchivedIds - archivedIds) + (archivedIds - newArchivedIds)
    archivedIds = newArchivedIds
    movedIds = movedIds - nowMoved + nowMoved
    return movedIds
  }
}
