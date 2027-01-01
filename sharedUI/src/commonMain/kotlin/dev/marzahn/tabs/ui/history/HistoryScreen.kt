package dev.marzahn.tabs.ui.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.common.ConnectedToggleGroup
import dev.marzahn.tabs.ui.common.SaveErrorSnackbarEffect
import dev.marzahn.tabs.ui.common.ScreenTopBar
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.common.barColor
import dev.marzahn.tabs.ui.common.centeredContentWidth
import dev.marzahn.tabs.ui.common.collapsingUnlessSmallScrollBehavior
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.history_back
import dev.marzahn.tabs.ui.resources.history_error
import dev.marzahn.tabs.ui.resources.history_save_error
import dev.marzahn.tabs.ui.resources.history_tab_adherence
import dev.marzahn.tabs.ui.resources.history_tab_by_day
import dev.marzahn.tabs.ui.resources.history_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HistoryScreen(
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: HistoryViewModel = koinViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  key(viewModel) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME, onEvent = viewModel::onForeground)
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

  HistoryScreenContent(uiState, rememberIs24HourFormat(), actions, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryScreenContent(
  uiState: HistoryUiState,
  is24Hour: Boolean,
  actions: HistoryScreenActions,
  modifier: Modifier = Modifier,
) {
  val scrollBehavior = collapsingUnlessSmallScrollBehavior()
  val snackbarHostState = remember { SnackbarHostState() }

  SaveErrorSnackbarEffect(
    errorId = (uiState as? HistoryUiState.Content)?.writeErrorId,
    message = stringResource(Res.string.history_save_error),
    snackbarHostState = snackbarHostState,
    onDismiss = { actions.onClearWriteError() },
  )

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.surface,
    snackbarHost = { TabsSnackbarHost(snackbarHostState) },
    topBar = {
      ScreenTopBar(
        title = Res.string.history_title,
        onBack = actions.onBack,
        scrollBehavior = scrollBehavior,
        backLabel = Res.string.history_back,
      )
    },
  ) { innerPadding ->
    val body = Modifier
      .fillMaxSize()
      .padding(top = innerPadding.calculateTopPadding(), bottom = innerPadding.calculateBottomPadding())
    when (uiState) {
      HistoryUiState.Loading -> Unit
      HistoryUiState.Error -> HistoryErrorContent(body)
      is HistoryUiState.Content -> HistoryViews(uiState, is24Hour, actions, scrollBehavior, body)
    }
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
private fun HistoryViews(
  content: HistoryUiState.Content,
  is24Hour: Boolean,
  actions: HistoryScreenActions,
  scrollBehavior: TopAppBarScrollBehavior,
  modifier: Modifier = Modifier,
) {
  val barColor by scrollBehavior.barColor()
  ForgetListOffsetOnNewPageEffect(content.page, scrollBehavior.state)
  Column(modifier) {
    ViewChoice(content.selectedTab, actions.onSelectTab, Modifier.partOfBar { barColor })
    MovingPages(content, HistoryUiState.Content::selectedTab, scrollBehavior.nestedScrollConnection) { shown, bar ->
      when (shown.selectedTab) {
        HistoryTab.ByDay -> HistoryDayTab(shown, is24Hour, actions, bar) { barColor }
        HistoryTab.Adherence -> HistoryAdherenceTab(shown.adherenceItems, Modifier.fillMaxSize().nestedScroll(bar))
      }
    }
  }
}

private val HistoryUiState.Content.page: String
  get() = if (selectedTab == HistoryTab.ByDay) selectedDate.toString() else selectedTab.name

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForgetListOffsetOnNewPageEffect(page: String, topBar: TopAppBarState) {
  var lastPage by rememberSaveable { mutableStateOf(page) }
  SideEffect(page) {
    if (page != lastPage) {
      topBar.contentOffset = 0f
      lastPage = page
    }
  }
}

@Composable
private fun ViewChoice(selected: HistoryTab, onSelect: (HistoryTab) -> Unit, modifier: Modifier = Modifier) {
  val byDay = stringResource(Res.string.history_tab_by_day)
  val adherence = stringResource(Res.string.history_tab_adherence)
  ConnectedToggleGroup(
    options = HistoryTab.entries,
    selected = selected,
    label = { tab -> if (tab == HistoryTab.ByDay) byDay else adherence },
    enabled = true,
    onSelect = onSelect,
    modifier = modifier
      .historyColumn()
      .padding(horizontal = TabsTheme.spacing.screenMargin)
      .padding(top = TabsTheme.spacing.small),
  )
}

internal fun Modifier.partOfBar(color: () -> Color): Modifier = fillMaxWidth().drawBehind { drawRect(color()) }

@Composable
internal fun Modifier.historyColumn(): Modifier =
  windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    .centeredContentWidth()
    .fillMaxWidth()

@Composable
private fun HistoryErrorContent(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .historyColumn()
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
