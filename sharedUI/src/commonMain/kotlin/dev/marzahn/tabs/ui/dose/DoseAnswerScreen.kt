package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatFullDate
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.common.stableKey
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_cancel
import dev.marzahn.tabs.ui.resources.dose_answer_confirm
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
import dev.marzahn.tabs.ui.resources.dose_answer_remaining
import dev.marzahn.tabs.ui.resources.dose_answer_save_error
import dev.marzahn.tabs.ui.resources.dose_answer_take_all
import dev.marzahn.tabs.ui.resources.dose_answer_taken_at_label
import dev.marzahn.tabs.ui.resources.dose_answer_taken_at_now
import dev.marzahn.tabs.ui.resources.dose_answer_title
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.resources.ic_dose_clock
import dev.marzahn.tabs.ui.resources.ic_dose_done_all
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val CHIP_ICON_SIZE = 18.dp
private val CHIP_MIN_HEIGHT = 40.dp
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
)

@Composable
fun DoseAnswerScreen(
  dueAt: LocalDateTime,
  onNavigateToToday: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: DoseAnswerViewModel = koinViewModel(
    key = dueAt.toString(),
    parameters = { parametersOf(dueAt) },
  ),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val is24Hour = rememberIs24HourFormat()
  var resumeCount by remember { mutableIntStateOf(0) }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = true,
    onBackCompleted = onNavigateToToday,
  )

  LifecycleResumeEffect(viewModel) {
    resumeCount++
    if (resumeCount > 1) {
      viewModel.onResume()
    }
    onPauseOrDispose { }
  }

  DoseAnswerContent(
    state = state,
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
    ),
    modifier = modifier,
  )
}

@Composable
internal fun DoseAnswerContent(
  state: DoseAnswerUiState,
  is24Hour: Boolean,
  callbacks: DoseAnswerCallbacks,
  modifier: Modifier = Modifier,
) {
  val dueTimeText = formatClockTime(state.dueAt.time, is24Hour)
  val dueDateText = formatFullDate(state.dueAt.date)
  val snackbarHostState = remember { SnackbarHostState() }
  val saveErrorText = stringResource(Res.string.dose_answer_save_error)
  val currentCallbacks by rememberUpdatedState(callbacks)
  val writeErrorId = (state.content as? DoseAnswerContentState.Active)?.writeErrorId

  LaunchedEffect(writeErrorId) {
    if (writeErrorId != null) {
      snackbarHostState.showSnackbar(saveErrorText)
      currentCallbacks.onDismissWriteError(writeErrorId)
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    DoseAnswerScaffoldBody(
      content = state.content,
      dueTimeText = dueTimeText,
      dueDateText = dueDateText,
      is24Hour = is24Hour,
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
        DoseAnswerContentState.AllAnswered -> AllAnsweredBody(
          dueTimeText = dueTimeText,
          onGoToToday = callbacks.onNavigateToToday,
          modifier = Modifier.weight(1f),
        )
        DoseAnswerContentState.Empty -> MessageWithTodayAction(
          title = stringResource(Res.string.dose_answer_empty_title),
          body = stringResource(Res.string.dose_answer_empty_body, dueTimeText),
          onGoToToday = callbacks.onNavigateToToday,
          modifier = Modifier.weight(1f),
        )
        DoseAnswerContentState.Error -> MessageWithTodayAction(
          title = stringResource(Res.string.dose_answer_error_title),
          body = stringResource(Res.string.dose_answer_error_body),
          onGoToToday = callbacks.onNavigateToToday,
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
    IconButton(onClick = onBack) {
      Icon(
        painter = painterResource(Res.drawable.ic_dose_back),
        contentDescription = stringResource(Res.string.dose_answer_back),
        tint = MaterialTheme.colorScheme.onSurface,
      )
    }
    Spacer(modifier = Modifier.width(spacing.extraSmall))
    Column {
      Text(
        text = stringResource(Res.string.dose_answer_title, dueTimeText),
        style = MaterialTheme.typography.titleLarge.tabularFigures(),
        color = MaterialTheme.colorScheme.onSurface,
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
      contentPadding = PaddingValues(
        start = spacing.screenMargin,
        end = spacing.screenMargin,
        top = spacing.small,
        bottom = spacing.large,
      ),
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
    ActiveBottomBar(
      remainingCount = content.remainingCount,
      onTakeAll = callbacks.onTakeAll,
    )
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
      confirmLabel = stringResource(Res.string.dose_answer_confirm),
      cancelLabel = stringResource(Res.string.dose_answer_cancel),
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
  val chipText = if (isNow) {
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
    OutlinedButton(
      onClick = onClick,
      shape = MaterialTheme.shapes.small,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      contentPadding = PaddingValues(horizontal = spacing.medium),
      modifier = Modifier.defaultMinSize(minHeight = CHIP_MIN_HEIGHT),
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_dose_clock),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(CHIP_ICON_SIZE),
      )
      Spacer(modifier = Modifier.width(spacing.small))
      Text(
        text = chipText,
        style = MaterialTheme.typography.labelLarge.tabularFigures(),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun ActiveBottomBar(
  remainingCount: Int,
  onTakeAll: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .fillMaxWidth()
      .padding(
        start = spacing.screenMargin,
        end = spacing.screenMargin,
        top = spacing.medium,
        bottom = spacing.large,
      ),
  ) {
    Text(
      text = pluralStringResource(Res.plurals.dose_answer_remaining, remainingCount, remainingCount),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(spacing.medium))
    Button(
      onClick = onTakeAll,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = sizes.mainButtonHeight),
    ) {
      Text(text = stringResource(Res.string.dose_answer_take_all))
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AllAnsweredBody(
  dueTimeText: String,
  onGoToToday: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Column(modifier = modifier.fillMaxWidth()) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = spacing.extraExtraLarge),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(sizes.heroBadge)
          .clip(MaterialShapes.Cookie4Sided.toShape())
          .background(MaterialTheme.colorScheme.secondaryContainer),
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_dose_done_all),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.size(sizes.heroIcon),
        )
      }
      Spacer(modifier = Modifier.height(spacing.extraExtraLarge))
      Text(
        text = stringResource(Res.string.dose_answer_all_done_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(spacing.small))
      Text(
        text = stringResource(Res.string.dose_answer_all_done_body, dueTimeText),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
    GoToTodayBottomBar(onGoToToday = onGoToToday)
  }
}

@Composable
private fun MessageWithTodayAction(
  title: String,
  body: String,
  onGoToToday: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = modifier.fillMaxWidth()) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = spacing.extraExtraLarge),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(spacing.small))
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
    GoToTodayBottomBar(onGoToToday = onGoToToday)
  }
}

@Composable
private fun GoToTodayBottomBar(onGoToToday: () -> Unit) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(
        start = spacing.screenMargin,
        end = spacing.screenMargin,
        top = spacing.medium,
        bottom = spacing.large,
      ),
  ) {
    Button(
      onClick = onGoToToday,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = sizes.mainButtonHeight),
    ) {
      Text(text = stringResource(Res.string.dose_answer_go_to_today))
    }
  }
}
