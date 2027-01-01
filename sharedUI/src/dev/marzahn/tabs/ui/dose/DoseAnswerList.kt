package dev.marzahn.tabs.ui.dose

import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.createChildTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.SecondaryText
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonIcon
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.TabsTimePickerDialog
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.screenContentPadding
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.common.stableKey
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_taken_at_label
import dev.marzahn.tabs.ui.resources.dose_answer_taken_at_now
import dev.marzahn.tabs.ui.resources.dose_answer_time_picker_future_error
import dev.marzahn.tabs.ui.resources.dose_answer_time_picker_title
import dev.marzahn.tabs.ui.resources.ic_dose_clock
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalTransitionApi::class)
@Composable
internal fun DoseAnswerList(
  content: DoseAnswerContentState.Active,
  rows: Transition<List<DoseAnswerItem>>,
  is24Hour: Boolean,
  callbacks: DoseAnswerCallbacks,
) {
  val spacing = TabsTheme.spacing
  LazyColumn(
    modifier = Modifier.widthIn(max = TabsTheme.sizes.maxContentWidth),
    verticalArrangement = Arrangement.spacedBy(spacing.hairline),
    contentPadding = screenContentPadding(top = spacing.small, bottom = spacing.large),
  ) {
    item(key = "taken at") {
      TakenAtRow(
        takenAt = content.takenAt,
        isNow = content.isTakenAtNow,
        is24Hour = is24Hour,
        onClick = callbacks.onOpenTimePicker,
      )
    }
    itemsIndexed(
      items = content.items,
      key = { _, item -> item.doseRef.stableKey },
    ) { index, item ->
      DoseAnswerRow(
        row = rows.createChildTransition { items -> items.find { it.doseRef == item.doseRef } ?: item },
        shape = segmentedItemShape(index, content.items.size),
        is24Hour = is24Hour,
        onToggleExpand = { callbacks.onToggleExpand(item.doseRef) },
        onEditAmount = { callbacks.onEditAmount(item.doseRef) },
        onSkip = { callbacks.onSkip(item.doseRef) },
        onTake = { callbacks.onTake(item.doseRef) },
      )
    }
  }
  DoseAnswerDialogs(content = content, is24Hour = is24Hour, callbacks = callbacks)
}

@Composable
private fun DoseAnswerDialogs(
  content: DoseAnswerContentState.Active,
  is24Hour: Boolean,
  callbacks: DoseAnswerCallbacks,
) {
  when (val dialog = content.openDialog) {
    null -> Unit
    is DoseAnswerDialog.TakenTime -> TabsTimePickerDialog(
      title = stringResource(Res.string.dose_answer_time_picker_title),
      initialTime = content.takenAt,
      is24Hour = is24Hour,
      onDismiss = callbacks.onDismissTimePicker,
      onConfirm = { picked -> callbacks.onConfirmTakenTime(picked.hour, picked.minute) },
      errorText = if (dialog.isLaterThanNow) {
        stringResource(Res.string.dose_answer_time_picker_future_error)
      } else {
        null
      },
    )
    is DoseAnswerDialog.EditAmount -> content.items.find { it.doseRef == dialog.doseRef }?.let { item ->
      EditAmountDialog(
        item = item,
        onConfirm = { amount -> callbacks.onConfirmAmount(item.doseRef, amount) },
        onDismiss = { callbacks.onEditAmount(null) },
      )
    }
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
    modifier = Modifier
      .padding(bottom = spacing.medium)
      .fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(spacing.medium),
  ) {
    SecondaryText(stringResource(Res.string.dose_answer_taken_at_label))
    TabsButton(TabsButtonStyle.Outlined, onClick) {
      TabsButtonIcon(Res.drawable.ic_dose_clock)
      Text(text = buttonText, style = LocalTextStyle.current.tabularFigures())
    }
  }
}
