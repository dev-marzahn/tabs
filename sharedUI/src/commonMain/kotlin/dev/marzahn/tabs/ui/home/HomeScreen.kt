package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNotice
import dev.marzahn.tabs.ui.addmedication.SavedMedicationNoticeHolder
import dev.marzahn.tabs.ui.addmedication.SavedMedicationSnackbarCallbacks
import dev.marzahn.tabs.ui.addmedication.SavedMedicationSnackbarEffect
import dev.marzahn.tabs.ui.common.formatFullDate
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.common.stableKey
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_add_medication
import dev.marzahn.tabs.ui.resources.home_error
import dev.marzahn.tabs.ui.resources.home_no_doses_today
import dev.marzahn.tabs.ui.resources.home_save_error
import dev.marzahn.tabs.ui.resources.home_section_next
import dev.marzahn.tabs.ui.resources.home_title
import dev.marzahn.tabs.ui.resources.ic_home_add
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
  onAddMedication: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: HomeViewModel = koinViewModel(),
  savedNoticeHolder: SavedMedicationNoticeHolder = koinInject(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val savedNotice by savedNoticeHolder.notice.collectAsStateWithLifecycle()
  val savedNoticeCallbacks = remember(savedNoticeHolder, viewModel) {
    SavedMedicationSnackbarCallbacks(
      onRetryReminder = viewModel::retryReminderScheduling,
      onRetrySucceeded = savedNoticeHolder::markReminderScheduled,
      onAnswered = savedNoticeHolder::consume,
    )
  }
  val lifecycleOwner = LocalLifecycleOwner.current

  DisposableEffect(lifecycleOwner, viewModel) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.onForeground()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val is24Hour = rememberIs24HourFormat()

  HomeScreenContent(
    uiState = uiState,
    is24Hour = is24Hour,
    onAddMedication = onAddMedication,
    onTurnOnNotifications = viewModel::onTurnOnNotifications,
    onAllowExactAlarms = viewModel::onAllowExactAlarms,
    doseSheet = viewModel.doseSheet,
    savedNotice = savedNotice,
    savedNoticeCallbacks = savedNoticeCallbacks,
    modifier = modifier,
  )
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeScreenContent(
  uiState: HomeUiState,
  is24Hour: Boolean,
  onAddMedication: () -> Unit,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  doseSheet: DoseSheetController,
  savedNotice: SavedMedicationNotice?,
  savedNoticeCallbacks: SavedMedicationSnackbarCallbacks,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  val snackbarHostState = remember { SnackbarHostState() }
  val saveErrorText = stringResource(Res.string.home_save_error)
  val currentDoseSheet by rememberUpdatedState(doseSheet)
  val writeErrorId = (uiState as? HomeUiState.Content)?.writeErrorId
  val today = (uiState as? HomeUiState.Content)?.today
  val isFabExpanded by remember(listState) {
    derivedStateOf {
      listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
    }
  }

  LaunchedEffect(writeErrorId) {
    if (writeErrorId != null) {
      snackbarHostState.showSnackbar(saveErrorText)
      currentDoseSheet.dismissWriteError(writeErrorId)
    }
  }

  SavedMedicationSnackbarEffect(
    notice = savedNotice,
    today = today,
    is24Hour = is24Hour,
    snackbarHostState = snackbarHostState,
    callbacks = savedNoticeCallbacks,
  )

  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      if (uiState is HomeUiState.Content) {
        TodayTopBar(today = uiState.today, scrollBehavior = scrollBehavior)
      }
    },
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    floatingActionButton = {
      if (uiState is HomeUiState.Content) {
        AddMedicationFab(expanded = isFabExpanded, onClick = onAddMedication)
      }
    },
  ) { innerPadding ->
    HomeScaffoldBody(
      uiState = uiState,
      listState = listState,
      is24Hour = is24Hour,
      onTurnOnNotifications = onTurnOnNotifications,
      onAllowExactAlarms = onAllowExactAlarms,
      doseSheet = doseSheet,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TodayTopBar(
  today: LocalDate,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  LargeFlexibleTopAppBar(
    title = {
      Text(
        text = stringResource(Res.string.home_title),
        style = MaterialTheme.typography.headlineLargeEmphasized,
      )
    },
    subtitle = {
      Text(
        text = formatFullDate(today),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    scrollBehavior = scrollBehavior,
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
      titleContentColor = MaterialTheme.colorScheme.onSurface,
      subtitleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
  )
}

@Composable
private fun AddMedicationFab(
  expanded: Boolean,
  onClick: () -> Unit,
) {
  ExtendedFloatingActionButton(
    onClick = onClick,
    expanded = expanded,
    shape = MaterialTheme.shapes.large,
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    icon = {
      Icon(
        painter = painterResource(Res.drawable.ic_home_add),
        contentDescription = null,
      )
    },
    text = { Text(text = stringResource(Res.string.home_add_medication)) },
    modifier = Modifier.height(TabsTheme.sizes.mainButtonHeight),
  )
}

@Suppress("LongParameterList")
@Composable
private fun HomeScaffoldBody(
  uiState: HomeUiState,
  listState: LazyListState,
  is24Hour: Boolean,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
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
        HomeLoadedContent(
          state = uiState,
          listState = listState,
          is24Hour = is24Hour,
          onTurnOnNotifications = onTurnOnNotifications,
          onAllowExactAlarms = onAllowExactAlarms,
          onDoseClick = doseSheet::open,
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
            onTake = doseSheet::confirmTake,
            onSkip = doseSheet::confirmSkip,
            onClearAnswer = doseSheet::clearAnswer,
            onDismiss = doseSheet::dismiss,
          )
        }
      }
    }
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
private fun HomeLoadedContent(
  state: HomeUiState.Content,
  listState: LazyListState,
  is24Hour: Boolean,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  onDoseClick: (HomeDoseItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  when (val body = state.body) {
    HomeBody.Empty -> EmptyLayout(
      notices = state.notices,
      onTurnOnNotifications = onTurnOnNotifications,
      onAllowExactAlarms = onAllowExactAlarms,
      modifier = modifier,
    )
    is HomeBody.Schedule -> ScheduleLayout(
      today = state.today,
      notices = state.notices,
      body = body,
      listState = listState,
      is24Hour = is24Hour,
      onTurnOnNotifications = onTurnOnNotifications,
      onAllowExactAlarms = onAllowExactAlarms,
      onDoseClick = onDoseClick,
      modifier = modifier,
    )
  }
}

@Composable
private fun EmptyLayout(
  notices: HomeNotices,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  if (notices.anyVisible) {
    Column(
      modifier = modifier
        .verticalScroll(rememberScrollState())
        .padding(horizontal = spacing.screenMargin),
    ) {
      Spacer(modifier = Modifier.height(spacing.large))
      NoticesColumn(
        notices = notices,
        onTurnOnNotifications = onTurnOnNotifications,
        onAllowExactAlarms = onAllowExactAlarms,
      )
      Spacer(modifier = Modifier.height(sizes.emptyNoticesGap))
      EmptyTodayContent()
      Spacer(modifier = Modifier.height(sizes.fabBottomClearance))
    }
  } else {
    Box(
      modifier = modifier
        .padding(horizontal = spacing.screenMargin)
        .padding(bottom = sizes.fabBottomClearance),
      contentAlignment = Alignment.Center,
    ) {
      EmptyTodayContent()
    }
  }
}

@Suppress("LongParameterList")
@Composable
private fun ScheduleLayout(
  today: LocalDate,
  notices: HomeNotices,
  body: HomeBody.Schedule,
  listState: LazyListState,
  is24Hour: Boolean,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  onDoseClick: (HomeDoseItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  LazyColumn(
    state = listState,
    modifier = modifier,
    contentPadding = PaddingValues(
      start = spacing.screenMargin,
      end = spacing.screenMargin,
      bottom = sizes.fabBottomClearance,
    ),
  ) {
    if (notices.anyVisible) {
      item(key = "notices") {
        Spacer(modifier = Modifier.height(spacing.large))
        NoticesColumn(
          notices = notices,
          onTurnOnNotifications = onTurnOnNotifications,
          onAllowExactAlarms = onAllowExactAlarms,
        )
      }
    }
    if (body.showNoDosesToday) {
      item(key = "no-doses-today") {
        Text(
          text = stringResource(Res.string.home_no_doses_today),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = spacing.extraLarge),
        )
      }
    }
    doseGroupItems(
      groups = body.groups,
      is24Hour = is24Hour,
      onDoseClick = onDoseClick,
    )
    if (body.nextMedications.isNotEmpty()) {
      nextMedicationItems(
        nextMedications = body.nextMedications,
        today = today,
        is24Hour = is24Hour,
      )
    }
  }
}

private fun LazyListScope.doseGroupItems(
  groups: List<HomeDoseGroup>,
  is24Hour: Boolean,
  onDoseClick: (HomeDoseItem) -> Unit,
) {
  groups.forEach { group ->
    item(key = "group-header:${group.key}") {
      DoseGroupHeader(group = group, is24Hour = is24Hour)
    }
    itemsIndexed(
      items = group.doses,
      key = { _, item -> "dose:${group.key}:${item.dose.ref.stableKey}" },
    ) { index, item ->
      if (index > 0) {
        Spacer(modifier = Modifier.height(TabsTheme.spacing.hairline))
      }
      DoseRow(
        item = item,
        shape = segmentedItemShape(index, group.doses.size),
        is24Hour = is24Hour,
        onClick = { onDoseClick(item) },
      )
    }
  }
}

private fun LazyListScope.nextMedicationItems(
  nextMedications: List<NextMedicationDose>,
  today: LocalDate,
  is24Hour: Boolean,
) {
  item(key = "next-header") {
    Text(
      text = stringResource(Res.string.home_section_next),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = TabsTheme.spacing.extraLarge, bottom = TabsTheme.spacing.small),
    )
  }
  itemsIndexed(
    items = nextMedications,
    key = { _, item -> "next:${item.medication.id}" },
  ) { index, item ->
    if (index > 0) {
      Spacer(modifier = Modifier.height(TabsTheme.spacing.hairline))
    }
    NextDoseRow(
      item = item,
      today = today,
      shape = segmentedItemShape(index, nextMedications.size),
      is24Hour = is24Hour,
    )
  }
}
