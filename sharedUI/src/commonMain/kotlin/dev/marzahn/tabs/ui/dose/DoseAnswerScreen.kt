package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.common.SaveErrorSnackbarEffect
import dev.marzahn.tabs.ui.common.SnackbarLayers
import dev.marzahn.tabs.ui.common.TabsSnackbarHost
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatFullDate
import dev.marzahn.tabs.ui.navigation.MovingSteps
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.navigation.untouchableWhile
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_save_error
import dev.marzahn.tabs.ui.resources.dose_answer_title
import dev.marzahn.tabs.ui.snooze.SnoozeNotice
import dev.marzahn.tabs.ui.snooze.SnoozeNoticeEffect
import dev.marzahn.tabs.ui.snooze.SnoozeNotices
import dev.marzahn.tabs.ui.snooze.failuresOf
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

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

  HoldTodayBackUntilSaved(viewModel.answerSaves)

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

@OptIn(ExperimentalMaterial3Api::class)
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
  val snackbars = remember { SnackbarLayers() }
  val step = remember { StepToAllAnswered() }
  val answers = step.follow(state.content)
  val scrollBehavior = doseAnswerScrollBehavior()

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
  focus.OnScreenTitleWhileLastAnswersMoveEffect(step)
  ForgetListOffsetOnceLeftEffect(answers.content, scrollBehavior.state)

  val answerTaps = Modifier.ignoreSecondTapAtTheSamePlace().untouchableWhile(step.isUnderway)
  Scaffold(
    topBar = {
      DoseAnswerTopBar(
        title = stringResource(Res.string.dose_answer_title, dueTimeText),
        date = formatFullDate(state.dueAt.date),
        scrollBehavior = scrollBehavior,
        screenReader = focus.screenReader,
        onBack = callbacks.onNavigateToToday,
      )
    },
    bottomBar = {
      Box(modifier = answerTaps) {
        ReplacedAtOnceWithoutMotion(answers.content) {
          DoseAnswerBottomBar(answers.content, focus, callbacks)
        }
      }
    },
    modifier = modifier
      .nestedScroll(scrollBehavior.nestedScrollConnection)
      .fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { TabsSnackbarHost(snackbars) },
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .then(answerTaps),
    ) {
      ReplacedAtOnceWithoutMotion(answers.content) {
        DoseAnswerBody(answers, step, dueTimeText, is24Hour, focus, callbacks)
      }
    }
  }
}

@Composable
private fun DoseAnswerBody(
  answers: ShownAnswers,
  step: StepToAllAnswered,
  dueTimeText: String,
  is24Hour: Boolean,
  focus: DoseAnswerFocus,
  callbacks: DoseAnswerCallbacks,
) {
  val loaded = answers.content
  if (loaded !is DoseAnswerContentState.Loaded) return
  MovingSteps(
    step = loaded,
    positionOf = { if (it is DoseAnswerContentState.Active) 0 else 1 },
    movement = step.movement,
  ) { content ->
    when (content) {
      is DoseAnswerContentState.Active -> DoseAnswerList(content, answers.rows, is24Hour, callbacks)
      is DoseAnswerContentState.Message -> {
        focus.OnMessageOnceStepIsOverEffect(step)
        DoseAnswerMessage(content, dueTimeText, focus)
      }
    }
  }
}
