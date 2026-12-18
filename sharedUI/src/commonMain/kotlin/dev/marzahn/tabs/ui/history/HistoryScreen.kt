package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_back
import dev.marzahn.tabs.ui.resources.history_error
import dev.marzahn.tabs.ui.resources.history_save_error
import dev.marzahn.tabs.ui.resources.history_tab_adherence
import dev.marzahn.tabs.ui.resources.history_tab_by_day
import dev.marzahn.tabs.ui.resources.history_title
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HistoryScreen(
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: HistoryViewModel = koinViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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

  val actions = remember(onBack, viewModel) {
    HistoryScreenActions(
      onBack = onBack,
      onSelectTab = viewModel::selectTab,
      onPreviousDay = { viewModel.stepDay(-1) },
      onNextDay = { viewModel.stepDay(1) },
      onSelectDate = viewModel::selectDate,
      onOpenMissedSheet = viewModel::openMissedSheet,
      onClearWriteError = viewModel::clearWriteError,
      missedSheetActions = MissedSheetActions(
        onSelectDate = viewModel::selectSheetDate,
        onSelectTime = viewModel::selectSheetTime,
        onConfirmTake = viewModel::markMissedAsTaken,
        onClearAnswer = viewModel::clearMissedAnswer,
        onDismiss = viewModel::dismissMissedSheet,
      ),
    )
  }

  HistoryScreenContent(
    uiState = uiState,
    is24Hour = rememberIs24HourFormat(),
    actions = actions,
    modifier = modifier,
  )
}

@Composable
internal fun HistoryScreenContent(
  uiState: HistoryUiState,
  is24Hour: Boolean,
  actions: HistoryScreenActions,
  modifier: Modifier = Modifier,
) {
  val snackbarHostState = remember { SnackbarHostState() }
  val saveErrorMessage = stringResource(Res.string.history_save_error)
  val writeErrorId = (uiState as? HistoryUiState.Content)?.writeErrorId

  LaunchedEffect(writeErrorId) {
    if (writeErrorId != null) {
      snackbarHostState.showSnackbar(saveErrorMessage)
      actions.onClearWriteError()
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.surface,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = { HistoryTopAppBar(onBack = actions.onBack) },
  ) { innerPadding ->
    HistoryBody(
      uiState = uiState,
      is24Hour = is24Hour,
      actions = actions,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    )
  }

  val content = uiState as? HistoryUiState.Content
  val sheet = content?.missedSheet
  if (content != null && sheet != null) {
    HistoryMissedSheet(
      sheet = sheet,
      today = content.today,
      is24Hour = is24Hour,
      actions = actions.missedSheetActions,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryTopAppBar(onBack: () -> Unit) {
  TopAppBar(
    title = {
      Text(
        text = stringResource(Res.string.history_title),
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    navigationIcon = {
      IconButton(onClick = onBack) {
        Icon(
          painter = painterResource(Res.drawable.ic_dose_back),
          contentDescription = stringResource(Res.string.history_back),
        )
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surface,
    ),
  )
}

@Composable
private fun HistoryBody(
  uiState: HistoryUiState,
  is24Hour: Boolean,
  actions: HistoryScreenActions,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier,
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = TabsTheme.sizes.maxContentWidth),
    ) {
      when (uiState) {
        HistoryUiState.Loading -> Unit
        HistoryUiState.Error -> HistoryErrorContent()
        is HistoryUiState.Content -> {
          HistoryTabs(
            selectedTab = uiState.selectedTab,
            onSelectTab = actions.onSelectTab,
          )
          when (uiState.selectedTab) {
            HistoryTab.ByDay -> HistoryDayTab(
              state = uiState,
              is24Hour = is24Hour,
              onPreviousDay = actions.onPreviousDay,
              onNextDay = actions.onNextDay,
              onSelectDate = actions.onSelectDate,
              onOpenMissedSheet = actions.onOpenMissedSheet,
              modifier = Modifier.weight(1f),
            )
            HistoryTab.Adherence -> HistoryAdherenceTab(
              items = uiState.adherenceItems,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryTabs(
  selectedTab: HistoryTab,
  onSelectTab: (HistoryTab) -> Unit,
) {
  val selectedIndex = if (selectedTab == HistoryTab.ByDay) 0 else 1
  PrimaryTabRow(
    selectedTabIndex = selectedIndex,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Tab(
      selected = selectedTab == HistoryTab.ByDay,
      onClick = { onSelectTab(HistoryTab.ByDay) },
      selectedContentColor = MaterialTheme.colorScheme.primary,
      unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      text = {
        Text(
          text = stringResource(Res.string.history_tab_by_day),
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
    )
    Tab(
      selected = selectedTab == HistoryTab.Adherence,
      onClick = { onSelectTab(HistoryTab.Adherence) },
      selectedContentColor = MaterialTheme.colorScheme.primary,
      unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      text = {
        Text(
          text = stringResource(Res.string.history_tab_adherence),
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
    )
  }
}

@Composable
private fun HistoryErrorContent() {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = TabsTheme.spacing.extraExtraLarge),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(Res.string.history_error),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}
