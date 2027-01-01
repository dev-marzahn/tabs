package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.DoseDisplayState
import dev.marzahn.tabs.ui.common.FullHeightBottomSheet
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_sheet_due_missed
import dev.marzahn.tabs.ui.resources.home_sheet_due_today
import dev.marzahn.tabs.ui.resources.home_sheet_due_yesterday
import dev.marzahn.tabs.ui.resources.home_sheet_time_picker_title
import dev.marzahn.tabs.ui.snooze.SnoozeRequest
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DoseBottomSheet(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onSelectTakenTime: (LocalTime) -> Unit,
  answerActions: DoseAnswerActions,
  onDismiss: () -> Unit,
  onSnooze: (SnoozeRequest) -> Unit,
  sheetState: SheetState,
  modifier: Modifier = Modifier,
) {
  var showTimePicker by retain { mutableStateOf(false) }

  FullHeightBottomSheet(onDismiss, modifier, sheetState) {
    Column(
      Modifier
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(bottom = TabsTheme.spacing.extraExtraLarge),
    ) {
      DoseSheetContent(
        sheet = sheet,
        is24Hour = is24Hour,
        onSelectTakenDate = onSelectTakenDate,
        onOpenTimePicker = { showTimePicker = true },
        answerActions = answerActions,
      )
      sheet.snooze?.let { snooze ->
        SnoozeDueDoses(
          snooze = snooze,
          is24Hour = is24Hour,
          onSnooze = { onSnooze(snooze.request) },
          modifier = Modifier
            .padding(horizontal = TabsTheme.spacing.extraExtraLarge)
            .padding(top = TabsTheme.spacing.small),
        )
      }
    }
  }

  if (showTimePicker) {
    TabsTimePickerDialog(
      initialTime = sheet.selectedTakenAt,
      is24Hour = is24Hour,
      title = stringResource(Res.string.home_sheet_time_picker_title),
      titleStyle = MaterialTheme.typography.headlineSmallEmphasized,
      onConfirm = { picked ->
        showTimePicker = false
        onSelectTakenTime(picked)
      },
      onDismiss = { showTimePicker = false },
    )
  }
}

@Composable
private fun DoseSheetContent(
  sheet: DoseSheetState,
  is24Hour: Boolean,
  onSelectTakenDate: (LocalDate) -> Unit,
  onOpenTimePicker: () -> Unit,
  answerActions: DoseAnswerActions,
) {
  val spacing = TabsTheme.spacing
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = spacing.extraExtraLarge),
  ) {
    DoseSheetHeader(sheet.item, isSnoozeShown = sheet.snooze != null, is24Hour = is24Hour)
    Spacer(modifier = Modifier.height(spacing.extraLarge))

    when (val state = sheet.item.state) {
      DoseDisplayState.Due, DoseDisplayState.Coming -> UnansweredSheetBody(
        sheet = sheet,
        is24Hour = is24Hour,
        onSelectTakenDate = onSelectTakenDate,
        onOpenTimePicker = onOpenTimePicker,
        onSkip = answerActions.onSkip,
        onTake = answerActions.onTake,
      )
      DoseDisplayState.Missed -> MissedSheetBody(
        sheet = sheet,
        is24Hour = is24Hour,
        onOpenTimePicker = onOpenTimePicker,
        onTake = answerActions.onTake,
      )
      is DoseDisplayState.Taken -> if (state.recordedAfterMissed) {
        RecordedAfterMissedSheetBody(
          takenAt = state.takenAt.time,
          is24Hour = is24Hour,
          onClearAnswer = answerActions.onClearAnswer,
        )
      } else {
        TakenSheetBody(
          takenAt = state.takenAt.time,
          is24Hour = is24Hour,
          onSkip = answerActions.onSkip,
          onClearAnswer = answerActions.onClearAnswer,
        )
      }
      DoseDisplayState.Skipped -> SkippedSheetBody(
        sheet = sheet,
        is24Hour = is24Hour,
        onSelectTakenDate = onSelectTakenDate,
        onOpenTimePicker = onOpenTimePicker,
        onTake = answerActions.onTake,
        onClearAnswer = answerActions.onClearAnswer,
      )
    }
  }
}

@Composable
private fun DoseSheetHeader(item: HomeDoseItem, isSnoozeShown: Boolean, is24Hour: Boolean) {
  val dose = item.dose
  val subtitle = when {
    item.isYesterday -> Res.string.home_sheet_due_yesterday
    item.state == DoseDisplayState.Missed -> Res.string.home_sheet_due_missed
    else -> Res.string.home_sheet_due_today
  }
  Column {
    SheetTitle(dose.medication.displayLabel(), isSnoozeShown = isSnoozeShown)
    Spacer(modifier = Modifier.height(TabsTheme.spacing.extraSmall))
    Text(
      text = stringResource(
        subtitle,
        formatAmountWithUnit(dose.amount, dose.medication.unit),
        formatClockTime(dose.scheduledAt.time, is24Hour),
      ),
      style = MaterialTheme.typography.bodyMedium.tabularFigures(),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
