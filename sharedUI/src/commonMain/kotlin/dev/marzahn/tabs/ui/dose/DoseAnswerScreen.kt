package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.ui.common.BadgeTone
import dev.marzahn.tabs.ui.common.CenteredMessage
import dev.marzahn.tabs.ui.common.HeroBadge
import dev.marzahn.tabs.ui.common.SaveErrorSnackbarEffect
import dev.marzahn.tabs.ui.common.ScreenTitle
import dev.marzahn.tabs.ui.common.SnackbarLayers
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonIcon
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.TabsIconButton
import dev.marzahn.tabs.ui.common.TabsIconButtonStyle
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.common.WideTabsButton
import dev.marzahn.tabs.ui.common.countStringResource
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatFullDate
import dev.marzahn.tabs.ui.common.screenContentPadding
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.common.stableKey
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_time_picker_future_error
import dev.marzahn.tabs.ui.resources.dose_answer_time_picker_title
import dev.marzahn.tabs.ui.resources.dose_answer_all_done_body
import dev.marzahn.tabs.ui.resources.dose_answer_all_done_title
import dev.marzahn.tabs.ui.resources.dose_answer_back
import dev.marzahn.tabs.ui.resources.dose_answer_empty_body
import dev.marzahn.tabs.ui.resources.dose_answer_empty_title
import dev.marzahn.tabs.ui.resources.dose_answer_error_body
import dev.marzahn.tabs.ui.resources.dose_answer_error_title
import dev.marzahn.tabs.ui.resources.dose_answer_go_to_today
import dev.marzahn.tabs.ui.resources.dose_answer_remaining_more
import dev.marzahn.tabs.ui.resources.dose_answer_remaining_one
import dev.marzahn.tabs.ui.resources.dose_answer_save_error
import dev.marzahn.tabs.ui.resources.dose_answer_taken_at_label
import dev.marzahn.tabs.ui.resources.dose_answer_taken_at_now
import dev.marzahn.tabs.ui.resources.dose_answer_title
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.resources.ic_dose_clock
import dev.marzahn.tabs.ui.resources.ic_dose_done_all
import dev.marzahn.tabs.ui.snooze.SnoozeNotice
import dev.marzahn.tabs.ui.snooze.SnoozeNoticeEffect
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import dev.marzahn.tabs.ui.snooze.failuresOf
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val TOP_BAR_MIN_HEIGHT = 64.dp

internal data class DoseAnswerCallbacks(
  val onNavigateToToday: () -> Unit,
  val onToggleExpand: (DoseRef) -> Unit,
  val onOpenTimePicker: () -> Unit,
  val onDismissTimePicker: () -> Unit,
  val onConfirmTakenTime: (Int, Int) -> Unit,
  val onEditAmount: (DoseRef?) -> Unit,
  val onConfirmAmount: (DoseRef, Amount) -> Unit,
  val onTake: (DoseRef) -> Unit,
  val onSkip: (DoseRef) -> Unit,
  val onTakeAll: () -> Unit,
  val onDismissWriteError: (Int) -> Unit,
  val onSnooze: () -> Unit,
  val onAcknowledgeSnoozeFailure: (SnoozeNotice) -> Unit,
)

@Composable
fun DoseAnswerScreen(
  dueAt: LocalDateTime,
  onNavigateToToday: () -> Unit,
  modifier: Modifier = Modifier,
  interceptsSystemBack: Boolean = true,
  viewModel: DoseAnswerViewModel = koinViewModel(
    key = dueAt.toString(),
    parameters = { parametersOf(dueAt) },
  ),
  snoozeNotices: SnoozeNotices = koinInject(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val unreadSnoozeNotices by snoozeNotices.unread.collectAsStateWithLifecycle()
  val is24Hour = rememberIs24HourFormat()

  LifecycleResumeEffect(viewModel) {
    viewModel.onResume()
    onPauseOrDispose { }
  }

  SideEffect(state.goesToToday) {
    if (state.goesToToday) onNavigateToToday()
  }

  HoldTodayBackUntilSaved(state.answerSaves, viewModel::onAcknowledgeAllSaved)

  SystemBackHandler(isEnabled = interceptsSystemBack, onBack = onNavigateToToday)

  DoseAnswerContent(
    state = state,
    snoozeFailures = unreadSnoozeNotices.failuresOf(dueAt),
    is24Hour = is24Hour,
    callbacks = DoseAnswerCallbacks(
      onNavigateToToday = onNavigateToToday,
      onToggleExpand = viewModel::onToggleExpanded,
      onOpenTimePicker = { viewModel.onTimePickerChange(true) },
      onDismissTimePicker = { viewModel.onTimePickerChange(false) },
      onConfirmTakenTime = viewModel::onConfirmTakenTime,
      onEditAmount = viewModel::onEditAmount,
      onConfirmAmount = viewModel::onConfirmAmount,
      onTake = viewModel::onTake,
      onSkip = viewModel::onSkip,
      onTakeAll = viewModel::onTakeAll,
      onDismissWriteError = viewModel::onDismissWriteError,
      onSnooze = viewModel::onSnooze,
      onAcknowledgeSnoozeFailure = snoozeNotices::acknowledge,
    ),
    modifier = modifier,
  )
}

@Composable
internal fun DoseAnswerContent(
  state: DoseAnswerUiState,
  snoozeFailures: List<SnoozeNotice>,
  is24Hour: Boolean,
  callbacks: DoseAnswerCallbacks,
  modifier: Modifier = Modifier,
  focus: DoseAnswerFocus = rememberDoseAnswerFocus(),
) {
  val dueTimeText = formatClockTime(state.dueAt.time, is24Hour)
  val dueDateText = formatFullDate(state.dueAt.date)
  val snackbars = remember { SnackbarLayers() }

  SaveErrorSnackbarEffect(
    errorId = state.writeErrorId,
    message = stringResource(Res.string.dose_answer_save_error),
    snackbarHostState = snackbars.front,
    onDismiss = callbacks.onDismissWriteError,
  )
  SnoozeNoticeEffect(
    unread = snoozeFailures,
    is24Hour = is24Hour,
    snackbars = snackbars,
    returnFocus = focus::returnToSnoozeOrWhatIsLeft,
    onAcknowledge = callbacks.onAcknowledgeSnoozeFailure,
  )
  focus.AfterSnoozeGoesEffect(state.content)

  Scaffold(
    bottomBar = { DoseAnswerBottomBar(state.content, focus, callbacks) },
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { TabsSnackbarHost(snackbars) },
  ) { innerPadding ->
    DoseAnswerScaffoldBody(
      content = state.content,
      dueTimeText = dueTimeText,
      dueDateText = dueDateText,
      is24Hour = is24Hour,
      focus = focus,
      callbacks = callbacks,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    )
  }
}

@Composable
private fun DoseAnswerScaffoldBody(
  content: DoseAnswerContentState,
  dueTimeText: String,
  dueDateText: String,
  is24Hour: Boolean,
  focus: DoseAnswerFocus,
  callbacks: DoseAnswerCallbacks,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier,
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = TabsTheme.sizes.maxContentWidth)
        .fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      DoseAnswerTopBar(
        dueTimeText = dueTimeText,
        dueDateText = dueDateText,
        onBack = callbacks.onNavigateToToday,
      )
      when (content) {
        DoseAnswerContentState.Loading -> Unit
        is DoseAnswerContentState.Active -> ActiveDoseAnswerBody(
          content = content,
          is24Hour = is24Hour,
          callbacks = callbacks,
          modifier = Modifier.weight(1f),
        )
        DoseAnswerContentState.AllAnswered -> AllAnsweredBody(dueTimeText, focus, Modifier.weight(1f))
        DoseAnswerContentState.Empty -> MessageInTheMiddle(
          title = stringResource(Res.string.dose_answer_empty_title),
          body = stringResource(Res.string.dose_answer_empty_body, dueTimeText),
          focus = focus,
          modifier = Modifier.weight(1f),
        )
        DoseAnswerContentState.Error -> MessageInTheMiddle(
          title = stringResource(Res.string.dose_answer_error_title),
          body = stringResource(Res.string.dose_answer_error_body),
          focus = focus,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun DoseAnswerTopBar(
  dueTimeText: String,
  dueDateText: String,
  onBack: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = TOP_BAR_MIN_HEIGHT)
      .padding(start = spacing.extraSmall, end = spacing.large, top = spacing.small, bottom = spacing.small),
  ) {
    TabsIconButton(
      icon = Res.drawable.ic_dose_back,
      label = stringResource(Res.string.dose_answer_back),
      onClick = onBack,
      style = TabsIconButtonStyle.Tonal,
    )
    Spacer(modifier = Modifier.width(spacing.extraSmall))
    Column {
      ScreenTitle(
        text = stringResource(Res.string.dose_answer_title, dueTimeText),
        style = MaterialTheme.typography.titleLarge.tabularFigures(),
      )
      Text(
        text = dueDateText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ActiveDoseAnswerBody(
  content: DoseAnswerContentState.Active,
  is24Hour: Boolean,
  callbacks: DoseAnswerCallbacks,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = modifier.fillMaxWidth()) {
    TakenAtRow(
      takenAt = content.takenAt,
      isNow = content.isTakenAtNow,
      is24Hour = is24Hour,
      onClick = callbacks.onOpenTimePicker,
    )
    LazyColumn(
      verticalArrangement = Arrangement.spacedBy(spacing.hairline),
      contentPadding = screenContentPadding(top = spacing.small, bottom = spacing.large),
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      itemsIndexed(
        items = content.items,
        key = { _, item -> item.doseRef.stableKey },
      ) { index, item ->
        DoseAnswerRow(
          item = item,
          shape = segmentedItemShape(index, content.items.size),
          is24Hour = is24Hour,
          onToggleExpand = { callbacks.onToggleExpand(item.doseRef) },
          onEditAmount = { callbacks.onEditAmount(item.doseRef) },
          onSkip = { callbacks.onSkip(item.doseRef) },
          onTake = { callbacks.onTake(item.doseRef) },
        )
      }
    }
  }
  ActiveDoseDialogs(content = content, is24Hour = is24Hour, callbacks = callbacks)
}

@Composable
private fun ActiveDoseDialogs(
  content: DoseAnswerContentState.Active,
  is24Hour: Boolean,
  callbacks: DoseAnswerCallbacks,
) {
  if (content.showTimePicker) {
    TabsTimePickerDialog(
      title = stringResource(Res.string.dose_answer_time_picker_title),
      initialTime = content.takenAt,
      is24Hour = is24Hour,
      onDismiss = callbacks.onDismissTimePicker,
      onConfirm = { picked -> callbacks.onConfirmTakenTime(picked.hour, picked.minute) },
      errorText = if (content.timePickerError) {
        stringResource(Res.string.dose_answer_time_picker_future_error)
      } else {
        null
      },
    )
  }
  val editingItem = content.editingAmountFor?.let { ref ->
    content.items.firstOrNull { it.doseRef == ref }
  }
  if (editingItem != null) {
    EditAmountDialog(
      item = editingItem,
      onConfirm = { amount -> callbacks.onConfirmAmount(editingItem.doseRef, amount) },
      onDismiss = { callbacks.onEditAmount(null) },
    )
  }
}

@Composable
private fun TakenAtRow(
  takenAt: LocalTime,
  isNow: Boolean,
  is24Hour: Boolean,
  onClick: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val timeText = formatClockTime(takenAt, is24Hour)
  val buttonText = if (isNow) {
    stringResource(Res.string.dose_answer_taken_at_now, timeText)
  } else {
    timeText
  }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(spacing.medium),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = spacing.screenMargin, vertical = spacing.small),
  ) {
    Text(
      text = stringResource(Res.string.dose_answer_taken_at_label),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TabsButton(TabsButtonStyle.Outlined, onClick) {
      TabsButtonIcon(Res.drawable.ic_dose_clock)
      Text(text = buttonText, style = LocalTextStyle.current.tabularFigures())
    }
  }
}

@Composable
private fun DoseAnswerBottomBar(
  content: DoseAnswerContentState,
  focus: DoseAnswerFocus,
  callbacks: DoseAnswerCallbacks,
) {
  val spacing = TabsTheme.spacing
  when (content) {
    DoseAnswerContentState.Loading -> Unit
    is DoseAnswerContentState.Active -> BottomBarColumn {
      Text(
        text = countStringResource(
          content.remainingCount,
          one = Res.string.dose_answer_remaining_one,
          more = Res.string.dose_answer_remaining_more,
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(spacing.medium))
      SnoozeAndTakeAll(content.isSnoozeOffered, callbacks.onTakeAll, callbacks.onSnooze, focus)
    }
    DoseAnswerContentState.AllAnswered, DoseAnswerContentState.Empty, DoseAnswerContentState.Error -> BottomBarColumn {
      WideTabsButton(
        stringResource(Res.string.dose_answer_go_to_today),
        callbacks.onNavigateToToday,
        TabsButtonStyle.Filled,
      )
    }
  }
}

@Composable
private fun BottomBarColumn(content: @Composable ColumnScope.() -> Unit) = Box(
  contentAlignment = Alignment.TopCenter,
  modifier = Modifier
    .fillMaxWidth()
    .navigationBarsPadding()
    .padding(screenContentPadding(top = TabsTheme.spacing.medium, bottom = TabsTheme.spacing.large)),
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.widthIn(max = TabsTheme.sizes.maxContentWidth),
    content = content,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AllAnsweredBody(
  dueTimeText: String,
  focus: DoseAnswerFocus,
  modifier: Modifier = Modifier,
) {
  MessageInTheMiddle(
    title = stringResource(Res.string.dose_answer_all_done_title),
    body = stringResource(Res.string.dose_answer_all_done_body, dueTimeText),
    focus = focus,
    modifier = modifier,
  ) {
    HeroBadge(Res.drawable.ic_dose_done_all, MaterialShapes.Cookie4Sided.toShape(), BadgeTone.Secondary)
    Spacer(modifier = Modifier.height(TabsTheme.spacing.extraExtraLarge))
  }
}

@Composable
private fun MessageInTheMiddle(
  title: String,
  body: String,
  focus: DoseAnswerFocus,
  modifier: Modifier = Modifier,
  badge: @Composable () -> Unit = {},
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier.padding(horizontal = TabsTheme.spacing.extraExtraLarge),
  ) {
    badge()
    CenteredMessage(
      title = title,
      body = body,
      titleModifier = focus.messageTitleModifier,
      titleStyle = MaterialTheme.typography.headlineSmall,
      bodyMaxWidth = null,
    )
  }
}
