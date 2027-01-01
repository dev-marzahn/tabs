package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.UnscheduledRow
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.screenContentPadding
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.common.stableKey
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_log_another_body
import dev.marzahn.tabs.ui.resources.home_log_another_title
import dev.marzahn.tabs.ui.resources.home_log_as_needed
import dev.marzahn.tabs.ui.resources.home_no_doses_today
import dev.marzahn.tabs.ui.resources.home_section_log
import dev.marzahn.tabs.ui.resources.home_section_next
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Suppress("LongParameterList")
@Composable
internal fun HomeLoadedContent(
  notices: TodayNotices,
  noticeActions: NoticeActions,
  state: HomeUiState.Content,
  onDoseClick: (HomeDoseItem) -> Unit,
  listState: LazyListState,
  is24Hour: Boolean,
  listNavigation: TodayListNavigation,
  modifier: Modifier = Modifier,
  answeredDoseFocus: AnsweredDoseFocus = rememberAnsweredDoseFocus(),
) {
  val shownNotices = notices.inOrder(noticeActions.onTurnOnNotifications, noticeActions.onAllowExactAlarms)
  val schedule = state.body as? HomeBody.Schedule
  val lowStockRows = lowStockRows(schedule?.lowStocks.orEmpty())
  val items = buildList {
    noticeItems(shownNotices)
    if (schedule == null) {
      movingItem(key = "empty") {
        if (shownNotices.isNotEmpty()) Spacer(Modifier.height(TabsTheme.sizes.emptyNoticesGap))
        EmptyTodayContent(allArchived = state.body == HomeBody.AllArchived, modifier = notices.firstItemBelowModifier)
      }
    } else {
      val doseRows = DoseRows(onDoseClick, answeredDoseFocus::rowModifier)
      scheduleItems(schedule, state.today, notices, lowStockRows, is24Hour, doseRows, listNavigation)
    }
  }
  answeredDoseFocus.AfterSheetEffect(state) { dose ->
    val doseKey = schedule?.itemKeyOf(dose)
    val index = items.indexOfFirst { it.key == doseKey }
    if (index >= 0) listState.showWholeItem(index)
  }
  StayAtTopWhenItemsArriveAbove(
    listState,
    TopItems(
      notices = shownNotices.map { it.kind },
      isAnyStockLow = lowStockRows.total > 0,
      firstGroupKey = schedule?.groups?.firstOrNull()?.key,
    ),
  )
  LazyColumn(
    state = listState,
    modifier = modifier,
    contentPadding = screenContentPadding(bottom = TabsTheme.sizes.fabBottomClearance),
    verticalArrangement = if (schedule == null && shownNotices.isEmpty()) Arrangement.Center else Arrangement.Top,
  ) {
    movingItems(items)
  }
}

private data class TopItems(
  val notices: List<TodayNoticeKind>,
  val isAnyStockLow: Boolean,
  val firstGroupKey: String?,
)

@Composable
private fun StayAtTopWhenItemsArriveAbove(listState: LazyListState, topItems: TopItems) {
  DisposableEffect(topItems) {
    if (listState.isAtTop) listState.requestScrollToItem(0)
    onDispose {}
  }
}

private suspend fun LazyListState.showWholeItem(index: Int) {
  val layout = layoutInfo
  val isWhole = layout.visibleItemsInfo.any { item ->
    item.index == index &&
      item.offset >= layout.viewportStartOffset &&
      item.offset + item.size <= layout.viewportEndOffset
  }
  if (!isWhole) scrollToItem(index)
}

internal val LazyListState.isAtTop: Boolean
  get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private class DoseRows(val onClick: (HomeDoseItem) -> Unit, val modifierOf: (DoseRef) -> Modifier)

@Suppress("LongParameterList")
private fun MutableList<MovingItem>.scheduleItems(
  body: HomeBody.Schedule,
  today: LocalDate,
  notices: TodayNotices,
  lowStockRows: LowStockRows,
  is24Hour: Boolean,
  doseRows: DoseRows,
  listNavigation: TodayListNavigation,
) {
  val isAnyLow = lowStockRows.total > 0
  val firstItemBelowCardsModifier = if (isAnyLow) Modifier else notices.firstItemBelowModifier
  if (isAnyLow) {
    movingItem(key = "low-stock") {
      CardGap(isFirstCard = !notices.anyVisible)
      LowStockCard(lowStockRows, listNavigation.onAddRefill, titleModifier = notices.firstItemBelowModifier)
    }
  }
  if (body.showNoDosesToday) {
    movingItem(key = "no-doses-today") {
      Text(
        text = stringResource(Res.string.home_no_doses_today),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = firstItemBelowCardsModifier.padding(top = TabsTheme.spacing.extraExtraLarge),
      )
    }
  }
  doseGroupItems(
    groups = body.groups,
    firstHeaderModifier = if (body.showNoDosesToday) Modifier else firstItemBelowCardsModifier,
    is24Hour = is24Hour,
    doseRows = doseRows,
    onIntakeClick = listNavigation.onEditIntake,
  )
  logIntakeItems(body.asNeededMedications, listNavigation.onLogIntake)
  if (body.nextMedications.isNotEmpty()) nextMedicationItems(body.nextMedications, today, is24Hour)
}

private fun HomeBody.Schedule.itemKeyOf(dose: DoseRef): String? =
  groups.find { group -> group.doses.any { it.dose.ref == dose } }?.itemKeyOf(dose)

private fun HomeDoseGroup.itemKeyOf(dose: DoseRef): String = "dose:$key:${dose.stableKey}"

private fun MutableList<MovingItem>.doseGroupItems(
  groups: List<HomeDoseGroup>,
  firstHeaderModifier: Modifier,
  is24Hour: Boolean,
  doseRows: DoseRows,
  onIntakeClick: (Long) -> Unit,
) {
  groups.forEachIndexed { groupIndex, group ->
    movingItem(key = "group-header:${group.key}") {
      DoseGroupHeader(
        group = group,
        is24Hour = is24Hour,
        modifier = if (groupIndex == 0) firstHeaderModifier else Modifier,
      )
    }
    group.doses.forEachIndexed { index, item ->
      movingItem(key = group.itemKeyOf(item.dose.ref)) {
        SegmentGap(index)
        Box(doseRows.modifierOf(item.dose.ref)) {
          DoseRow(
            item = item,
            shape = segmentedItemShape(index, group.rowCount),
            is24Hour = is24Hour,
            onClick = doseRows.onClick,
          )
        }
      }
    }
    group.unscheduledIntakes.forEachIndexed { intakeIndex, item ->
      val index = group.doses.size + intakeIndex
      movingItem(key = "intake:${item.intake.id}") {
        SegmentGap(index)
        UnscheduledRow(
          medication = item.medication,
          amount = item.intake.amount,
          takenAt = item.takenAt,
          shape = segmentedItemShape(index, group.rowCount),
          is24Hour = is24Hour,
          showArchived = false,
          interaction = RowInteraction.Click { onIntakeClick(item.intake.id) },
        )
      }
    }
  }
}

private fun MutableList<MovingItem>.logIntakeItems(
  asNeededMedications: List<Medication>,
  onLogIntake: (Long?) -> Unit,
) {
  val rowCount = asNeededMedications.size + 1
  movingItem(key = "log-header") {
    SectionHeader(text = stringResource(Res.string.home_section_log))
  }
  asNeededMedications.forEachIndexed { index, medication ->
    movingItem(key = "log:${medication.id}") {
      SegmentGap(index)
      LogIntakeRow(
        label = medication.displayLabel(),
        subtitle = stringResource(Res.string.home_log_as_needed),
        shape = segmentedItemShape(index, rowCount),
        onClick = { onLogIntake(medication.id) },
      )
    }
  }
  movingItem(key = "log:another") {
    SegmentGap(asNeededMedications.size)
    LogIntakeRow(
      label = stringResource(Res.string.home_log_another_title),
      subtitle = stringResource(Res.string.home_log_another_body),
      shape = segmentedItemShape(asNeededMedications.size, rowCount),
      onClick = { onLogIntake(null) },
    )
  }
}

private fun MutableList<MovingItem>.nextMedicationItems(
  nextMedications: List<NextMedicationDose>,
  today: LocalDate,
  is24Hour: Boolean,
) {
  movingItem(key = "next-header") {
    SectionHeader(text = stringResource(Res.string.home_section_next))
  }
  nextMedications.forEachIndexed { index, item ->
    movingItem(key = "next:${item.medication.id}") {
      SegmentGap(index)
      NextDoseRow(
        item = item,
        today = today,
        shape = segmentedItemShape(index, nextMedications.size),
        is24Hour = is24Hour,
      )
    }
  }
}

@Composable
private fun SegmentGap(index: Int) {
  if (index > 0) {
    Spacer(modifier = Modifier.height(TabsTheme.spacing.hairline))
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionHeader(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleMediumEmphasized,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.padding(top = TabsTheme.spacing.extraExtraLarge, bottom = TabsTheme.spacing.small),
  )
}
