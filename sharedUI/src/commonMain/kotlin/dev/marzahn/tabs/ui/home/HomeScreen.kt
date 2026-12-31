package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.addmedication.EditMedicationSnackbarEffect
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNotice
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNoticeHolder
import dev.marzahn.tabs.ui.addmedication.SavedMedicationSnackbarCallbacks
import dev.marzahn.tabs.ui.addmedication.SavedMedicationSnackbarEffect
import dev.marzahn.tabs.ui.backup.BackupSave
import dev.marzahn.tabs.ui.backup.BackupSaveSnackbarEffect
import dev.marzahn.tabs.ui.backup.BackupSaver
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.intake.IntakeNotice
import dev.marzahn.tabs.ui.intake.IntakeNoticeHolder
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_add_medication
import dev.marzahn.tabs.ui.resources.home_error
import dev.marzahn.tabs.ui.resources.home_save_error
import dev.marzahn.tabs.ui.resources.ic_home_add
import dev.marzahn.tabs.ui.snooze.SnoozeNotice
import dev.marzahn.tabs.ui.snooze.SnoozeNoticeEffect
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import dev.marzahn.tabs.ui.stock.StockNoticeSnackbarEffect
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
  onAddMedication: () -> Unit,
  topBarNavigation: TodayTopBarNavigation,
  listNavigation: TodayListNavigation,
  modifier: Modifier = Modifier,
  viewModel: HomeViewModel = koinViewModel(),
  savedNoticeHolder: SavedMedicationNoticeHolder = koinInject(),
  intakeNoticeHolder: IntakeNoticeHolder = koinInject(),
  backupSaver: BackupSaver = koinInject(),
  restoredReminders: RestoredReminders = koinInject(),
  snoozeNotices: SnoozeNotices = koinInject(),
  navigator: TabsNavigator = koinInject(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val savedNotice by savedNoticeHolder.notice.collectAsStateWithLifecycle()
  val intakeNotice by intakeNoticeHolder.notice.collectAsStateWithLifecycle()
  val backupSave by backupSaver.save.collectAsStateWithLifecycle()
  val restoredRemindersNotice by restoredReminders.notice.collectAsStateWithLifecycle()
  val snoozeNotice by snoozeNotices.unread.collectAsStateWithLifecycle()
  val savedNoticeCallbacks = remember(savedNoticeHolder, viewModel) {
    SavedMedicationSnackbarCallbacks(
      onRetryReminder = viewModel::retryReminderScheduling,
      onRetrySucceeded = savedNoticeHolder::markReminderScheduled,
      onAnswered = savedNoticeHolder::consume,
    )
  }
  key(viewModel) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME, onEvent = viewModel::onForeground)
  }

  val is24Hour = rememberIs24HourFormat()

  HomeScreenContent(
    uiState = uiState,
    is24Hour = is24Hour,
    onAddMedication = onAddMedication,
    topBarNavigation = topBarNavigation,
    listNavigation = listNavigation,
    noticeActions = NoticeActions(
      onCloseRestored = viewModel::onCloseRestoreNotice,
      onTurnOnNotifications = viewModel::onTurnOnNotifications,
      onAllowExactAlarms = viewModel::onAllowExactAlarms,
    ),
    doseSheet = viewModel.doseSheet,
    notices = HomeSnackbarNotices(
      saved = savedNotice,
      savedCallbacks = savedNoticeCallbacks,
      intake = intakeNotice,
      onIntakeConsume = intakeNoticeHolder::consume,
      backup = backupSave,
      onBackupAcknowledge = backupSaver::acknowledgeResult,
      restoredReminders = restoredRemindersNotice,
      onRetryRestoredReminders = restoredReminders::tryAgain,
      onDismissRestoredReminders = restoredReminders::dismiss,
      snooze = snoozeNotice,
      onAcknowledgeSnooze = snoozeNotices::acknowledge,
    ),
    onShowTop = {
      viewModel.doseSheet.dismiss()
      navigator.isTopOfTodayDue = false
    }.takeIf { navigator.isTopOfTodayDue },
    modifier = modifier,
  )
}

data class TodayTopBarNavigation(
  val onOpenHistory: () -> Unit,
  val onOpenMedications: () -> Unit,
  val onOpenSettings: () -> Unit,
)

data class TodayListNavigation(
  val onLogIntake: (medicationId: Long?) -> Unit,
  val onEditIntake: (intakeId: Long) -> Unit,
  val onAddRefill: (medicationId: Long) -> Unit,
)

internal data class NoticeActions(
  val onCloseRestored: () -> Unit,
  val onTurnOnNotifications: () -> Unit,
  val onAllowExactAlarms: () -> Unit,
)

internal data class HomeSnackbarNotices(
  val saved: SavedMedicationNotice?,
  val savedCallbacks: SavedMedicationSnackbarCallbacks,
  val intake: IntakeNotice?,
  val onIntakeConsume: (Long) -> Unit,
  val backup: BackupSave,
  val onBackupAcknowledge: () -> Unit,
  val restoredReminders: RestoredRemindersNotice?,
  val onRetryRestoredReminders: suspend () -> Boolean,
  val onDismissRestoredReminders: (RestoredRemindersNotice) -> Unit,
  val snooze: SnoozeNotice?,
  val onAcknowledgeSnooze: (SnoozeNotice) -> Unit,
)

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreenContent(
  uiState: HomeUiState,
  is24Hour: Boolean,
  onAddMedication: () -> Unit,
  topBarNavigation: TodayTopBarNavigation,
  listNavigation: TodayListNavigation,
  noticeActions: NoticeActions,
  doseSheet: DoseSheetController,
  onShowTop: (() -> Unit)?,
  notices: HomeSnackbarNotices,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val topBarState = rememberTopAppBarState()
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topBarState)
  val requestTop = remember(listState, topBarState) {
    {
      listState.requestScrollToItem(0)
      topBarState.heightOffset = 0f
      topBarState.contentOffset = 0f
    }
  }
  val snackbarHostState = remember { SnackbarHostState() }
  val isFabExpanded by remember(listState) {
    derivedStateOf {
      listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
    }
  }

  HomeSnackbarEffects(
    uiState = uiState,
    is24Hour = is24Hour,
    doseSheet = doseSheet,
    notices = notices,
    snackbarHostState = snackbarHostState,
  )

  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      if (uiState is HomeUiState.Content) {
        TodayTopBar(uiState.today, scrollBehavior, topBarNavigation)
      }
    },
    snackbarHost = { TabsSnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (uiState is HomeUiState.Content) {
        AddMedicationFab(expanded = isFabExpanded, onClick = onAddMedication)
      }
    },
  ) { innerPadding ->
    HomeScaffoldBody(
      uiState = uiState,
      requestTop = requestTop,
      onShowTop = onShowTop,
      listState = listState,
      is24Hour = is24Hour,
      listNavigation = listNavigation,
      noticeActions = noticeActions,
      doseSheet = doseSheet,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    )
  }
}

@Composable
private fun HomeSnackbarEffects(
  uiState: HomeUiState,
  is24Hour: Boolean,
  doseSheet: DoseSheetController,
  notices: HomeSnackbarNotices,
  snackbarHostState: SnackbarHostState,
) {
  val saveErrorText = stringResource(Res.string.home_save_error)
  val currentDoseSheet by rememberUpdatedState(doseSheet)
  val content = uiState as? HomeUiState.Content
  val writeErrorId = content?.writeErrorId

  LaunchedEffect(writeErrorId) {
    if (writeErrorId != null) {
      snackbarHostState.showSnackbar(saveErrorText)
      currentDoseSheet.dismissWriteError(writeErrorId)
    }
  }

  SavedMedicationSnackbarEffect(
    notice = notices.saved,
    today = content?.today,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    callbacks = notices.savedCallbacks,
  )

  IntakeNoticeSnackbarEffect(
    notice = notices.intake,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    onConsume = notices.onIntakeConsume,
  )

  EditMedicationSnackbarEffect(Home, snackbarHostState, is24Hour)

  StockNoticeSnackbarEffect(Home, snackbarHostState)

  BackupSaveSnackbarEffect(notices.backup, snackbarHostState, onAcknowledge = notices.onBackupAcknowledge)

  RestoredRemindersSnackbarEffect(
    notice = notices.restoredReminders,
    snackbarHostState = snackbarHostState,
    onRetry = notices.onRetryRestoredReminders,
    onDismiss = notices.onDismissRestoredReminders,
  )

  SnoozeNoticeEffect(
    notice = notices.snooze,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    returnFocus = rememberTodayTitleFocus()::moveOnceReaderIsBackOnToday,
    onAcknowledge = notices.onAcknowledgeSnooze,
  )
}

@Composable
private fun AddMedicationFab(
  expanded: Boolean,
  onClick: () -> Unit,
) {
  val label = stringResource(Res.string.home_add_medication)
  ExtendedFloatingActionButton(
    onClick = onClick,
    expanded = expanded,
    shape = MaterialTheme.shapes.large,
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    icon = {
      Icon(
        painter = painterResource(Res.drawable.ic_home_add),
        contentDescription = label,
      )
    },
    text = { Text(text = label) },
    modifier = Modifier.height(TabsTheme.sizes.mainButtonHeight),
  )
}

@Suppress("LongParameterList")
@Composable
private fun HomeScaffoldBody(
  uiState: HomeUiState,
  requestTop: () -> Unit,
  onShowTop: (() -> Unit)?,
  listState: LazyListState,
  is24Hour: Boolean,
  listNavigation: TodayListNavigation,
  noticeActions: NoticeActions,
  doseSheet: DoseSheetController,
  modifier: Modifier = Modifier,
) {
  val maxWidth = TabsTheme.sizes.maxContentWidth
  Box(
    modifier = modifier,
    contentAlignment = Alignment.TopCenter,
  ) {
    when (uiState) {
      HomeUiState.Loading -> Unit
      HomeUiState.Error -> HomeErrorState(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = maxWidth),
      )
      is HomeUiState.Content -> {
        val notices = todayNotices(uiState.notices, is24Hour, noticeActions.onCloseRestored)
        if (notices.isRestoredClosed) {
          ShowTopBeforeNextLayout(requestTop)
        }
        if (onShowTop != null) {
          ShowTopBeforeNextLayout {
            requestTop()
            onShowTop()
          }
        }
        HomeLoadedContent(
          notices = notices,
          noticeActions = noticeActions,
          state = uiState,
          onDoseClick = doseSheet::open,
          listState = listState,
          is24Hour = is24Hour,
          listNavigation = listNavigation,
          modifier = Modifier
            .fillMaxSize()
            .widthIn(max = maxWidth),
        )
        val sheet = uiState.doseSheet
        if (sheet != null) {
          DoseBottomSheet(
            sheet = sheet,
            is24Hour = is24Hour,
            onSelectTakenDate = doseSheet::selectTakenDate,
            onSelectTakenTime = doseSheet::selectTakenTime,
            answerActions = DoseAnswerActions(
              onTake = doseSheet::confirmTake,
              onSkip = doseSheet::confirmSkip,
              onClearAnswer = doseSheet::clearAnswer,
            ),
            onDismiss = doseSheet::dismiss,
            onSnooze = doseSheet::confirmSnooze,
          )
        }
      }
    }
  }
}

@Composable
private fun ShowTopBeforeNextLayout(requestTop: () -> Unit) {
  DisposableEffect(requestTop) {
    requestTop()
    onDispose {}
  }
}

@Composable
private fun HomeErrorState(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.padding(horizontal = TabsTheme.spacing.extraExtraLarge),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(Res.string.home_error),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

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
) {
  when (val body = state.body) {
    HomeBody.Empty, HomeBody.AllArchived -> EmptyLayout(
      notices = notices,
      allArchived = body == HomeBody.AllArchived,
      onTurnOnNotifications = noticeActions.onTurnOnNotifications,
      onAllowExactAlarms = noticeActions.onAllowExactAlarms,
      modifier = modifier,
    )
    is HomeBody.Schedule -> ScheduleLayout(
      today = state.today,
      notices = notices,
      body = body,
      listState = listState,
      is24Hour = is24Hour,
      listNavigation = listNavigation,
      onTurnOnNotifications = noticeActions.onTurnOnNotifications,
      onAllowExactAlarms = noticeActions.onAllowExactAlarms,
      onDoseClick = onDoseClick,
      modifier = modifier,
    )
  }
}

@Composable
private fun EmptyLayout(
  notices: TodayNotices,
  allArchived: Boolean,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val scrollState = key(notices.isRestoredClosed) { rememberScrollState() }
  Column(
    modifier = modifier
      .verticalScroll(scrollState)
      .padding(horizontal = spacing.screenMargin),
    verticalArrangement = if (notices.anyVisible) Arrangement.Top else Arrangement.Center,
  ) {
    if (notices.anyVisible) {
      Spacer(modifier = Modifier.height(spacing.large))
      NoticesColumn(
        notices = notices,
        onTurnOnNotifications = onTurnOnNotifications,
        onAllowExactAlarms = onAllowExactAlarms,
      )
      Spacer(modifier = Modifier.height(sizes.emptyNoticesGap))
    }
    EmptyTodayContent(allArchived = allArchived, modifier = notices.firstItemBelowModifier)
    Spacer(modifier = Modifier.height(sizes.fabBottomClearance))
  }
}
