package dev.marzahn.tabs.ui.intake

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.common.AmountFraction
import dev.marzahn.tabs.ui.common.AmountInputMode
import dev.marzahn.tabs.ui.common.amountInputModeFor
import dev.marzahn.tabs.ui.common.amountToInputFields
import dev.marzahn.tabs.ui.common.parseAmount
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

sealed interface IntakeTarget {
  data class Log(val medicationId: Long?) : IntakeTarget
  data class Edit(val intakeId: Long) : IntakeTarget
}

data class IntakeDraft(
  val medication: Medication?,
  val amountText: String = "",
  val fraction: AmountFraction? = null,
  val selectedTime: LocalTime? = null,
) {
  val amountInputMode: AmountInputMode
    get() = if (medication == null && fraction != null) {
      AmountInputMode.Fractional
    } else {
      amountInputModeFor(medication?.form)
    }

  fun parsedAmount(): Amount? = parseAmount(amountText, fraction, amountInputMode)
}

data class IntakeFormErrors(
  val medicationMissing: Boolean = false,
  val medicationGone: Boolean = false,
  val amount: Boolean = false,
) {
  val medication: Boolean
    get() = medicationMissing || medicationGone
}

data class IntakeTimeField(
  val time: LocalTime,
  val isNow: Boolean,
  val isLaterThanNow: Boolean,
  val isSkipped: Boolean,
) {
  val isError: Boolean get() = isLaterThanNow || isSkipped
}

enum class IntakeDialog {
  Discard,
  Remove,
}

data class SavedIntakeSummary(
  val medication: Medication,
  val amount: Amount,
  val takenAt: LocalTime,
)

sealed interface IntakeUiState {
  data object Loading : IntakeUiState
  data class Error(val isEdit: Boolean) : IntakeUiState
  data class Form(
    val saved: SavedIntakeSummary?,
    val choices: List<Medication>,
    val showChoicesHelp: Boolean,
    val draft: IntakeDraft,
    val time: IntakeTimeField,
    val errors: IntakeFormErrors,
    val isSaving: Boolean,
    val interceptsSystemBack: Boolean,
    val dialog: IntakeDialog?,
  ) : IntakeUiState {
    val isEdit: Boolean
      get() = saved != null
    val firstWrongField: IntakeField?
      get() = when {
        errors.medication -> IntakeField.Medication
        errors.amount -> IntakeField.Amount
        time.isError -> IntakeField.TakenAt
        else -> null
      }
  }
}

enum class IntakeField {
  Medication,
  Amount,
  TakenAt,
}

sealed interface IntakeEffect {
  data object Close : IntakeEffect
  data object SaveFailed : IntakeEffect
  data class FocusError(val field: IntakeField) : IntakeEffect
}

internal fun resolveTimeField(
  selectedTime: LocalTime?,
  now: LocalDateTime,
  zone: kotlinx.datetime.TimeZone,
): IntakeTimeField {
  val nowMinute = LocalTime(now.hour, now.minute)
  val time = selectedTime ?: nowMinute
  return IntakeTimeField(
    time = time,
    isNow = time == nowMinute,
    isLaterThanNow = time > nowMinute,
    isSkipped = LocalDateTime(now.date, time).toInstant(zone).toLocalDateTime(zone).time != time,
  )
}

internal fun draftFromAmount(medication: Medication, amount: Amount, takenAt: LocalTime): IntakeDraft {
  val (text, fraction) = amountToInputFields(amount, amountInputModeFor(medication.form))
  return IntakeDraft(medication, text, fraction, takenAt)
}
