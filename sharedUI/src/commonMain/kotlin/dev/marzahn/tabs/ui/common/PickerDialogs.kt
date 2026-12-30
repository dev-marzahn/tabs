package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

private const val MILLIS_PER_DAY = 86_400_000L

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabsTimePickerDialog(
  title: String,
  initialTime: LocalTime,
  is24Hour: Boolean,
  confirmLabel: String,
  cancelLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (LocalTime) -> Unit,
  errorText: String? = null,
  titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
) {
  val pickerState = retain { TimePickerState(initialTime.hour, initialTime.minute, is24Hour) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title, style = titleStyle) },
    text = {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small),
      ) {
        TimePicker(state = pickerState)
        if (errorText != null) {
          Text(
            text = errorText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      DialogButton(confirmLabel) { onConfirm(LocalTime(pickerState.hour, pickerState.minute)) }
    },
    dismissButton = { DialogButton(cancelLabel, onDismiss) },
  )
}

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabsDatePickerDialog(
  initialDate: LocalDate,
  confirmLabel: String,
  cancelLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (LocalDate) -> Unit,
  minDate: LocalDate? = null,
  maxDate: LocalDate? = null,
) {
  val minMillis = minDate?.let { it.toEpochDays() * MILLIS_PER_DAY }
  val maxMillis = maxDate?.let { it.toEpochDays() * MILLIS_PER_DAY }
  val yearRange = if (minDate != null && maxDate != null) {
    minDate.year..maxDate.year
  } else {
    DatePickerDefaults.YearRange
  }
  val selectableDates = if (minMillis != null || maxMillis != null) {
    object : SelectableDates {
      override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val afterMin = minMillis == null || utcTimeMillis >= minMillis
        val beforeMax = maxMillis == null || utcTimeMillis <= maxMillis
        return afterMin && beforeMax
      }

      override fun isSelectableYear(year: Int): Boolean {
        val afterMin = minDate == null || year >= minDate.year
        val beforeMax = maxDate == null || year <= maxDate.year
        return afterMin && beforeMax
      }
    }
  } else {
    DatePickerDefaults.AllDates
  }
  val locale = LocalLocale.current.platformLocale
  val pickerState = retain(locale, minDate, maxDate) {
    DatePickerState(
      locale = locale,
      initialSelectedDateMillis = initialDate.toEpochDays() * MILLIS_PER_DAY,
      yearRange = yearRange,
      selectableDates = selectableDates,
    )
  }

  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      DialogButton(confirmLabel) {
        val selectedMillis = pickerState.selectedDateMillis
        if (selectedMillis != null) {
          onConfirm(LocalDate.fromEpochDays(selectedMillis / MILLIS_PER_DAY))
        }
      }
    },
    dismissButton = { DialogButton(cancelLabel, onDismiss) },
  ) {
    HandlesStayUntilCovered { DatePicker(state = pickerState) }
  }
}

@Composable
private fun DialogButton(label: String, onClick: () -> Unit) = TextButton(onClick) { Text(label) }
