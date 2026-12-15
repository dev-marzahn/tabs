package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.text.format.DateFormat
import dev.marzahn.tabs.android.R
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import kotlinx.datetime.LocalTime
import java.util.Calendar

fun interface ReminderTimeFormatter {
  fun format(time: LocalTime): String
}

class AndroidReminderTimeFormatter(
  private val context: Context,
) : ReminderTimeFormatter {
  override fun format(time: LocalTime): String {
    val calendar = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, time.hour)
      set(Calendar.MINUTE, time.minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return DateFormat.getTimeFormat(context).format(calendar.time)
  }
}

interface ReminderStrings {
  fun medicationsDue(count: Int): String
  fun oneDoseTitle(medicationLabel: String): String
  fun oneDoseText(amountText: String, formattedTime: String): String
  fun doseLine(medicationLabel: String, amountText: String): String
  fun dueTime(formattedTime: String): String
  fun dueTimeSnoozed(formattedTime: String): String
  val actionTakeAll: String
  val actionTake: String
  val actionSnooze: String
  val actionSkipAll: String
  val actionSkip: String
}

class AndroidReminderStrings(
  private val context: Context,
) : ReminderStrings {
  override fun medicationsDue(count: Int): String =
    context.resources.getQuantityString(R.plurals.reminder_medications_due, count, count)

  override fun oneDoseTitle(medicationLabel: String): String =
    context.getString(R.string.reminder_one_dose_title, medicationLabel)

  override fun oneDoseText(amountText: String, formattedTime: String): String =
    context.getString(R.string.reminder_one_dose_text, amountText, formattedTime)

  override fun doseLine(medicationLabel: String, amountText: String): String =
    context.getString(R.string.reminder_dose_line, medicationLabel, amountText)

  override fun dueTime(formattedTime: String): String =
    context.getString(R.string.reminder_due_time, formattedTime)

  override fun dueTimeSnoozed(formattedTime: String): String =
    context.getString(R.string.reminder_due_time_snoozed, formattedTime)

  override val actionTakeAll: String
    get() = context.getString(R.string.reminder_action_take_all)

  override val actionTake: String
    get() = context.getString(R.string.reminder_action_take)

  override val actionSnooze: String
    get() = context.getString(R.string.reminder_action_snooze)

  override val actionSkipAll: String
    get() = context.getString(R.string.reminder_action_skip_all)

  override val actionSkip: String
    get() = context.getString(R.string.reminder_action_skip)
}

data class ReminderNotificationContent(
  val title: String,
  val collapsedText: String,
  val expandedLines: List<String>,
  val subText: String?,
  val publicTitle: String,
  val publicText: String,
  val takeActionLabel: String,
  val snoozeActionLabel: String,
  val skipActionLabel: String,
)

class ReminderTextFormatter(
  private val strings: ReminderStrings,
  private val timeFormatter: ReminderTimeFormatter,
) {
  fun format(group: ReminderGroup, snoozed: Boolean): ReminderNotificationContent {
    val formattedTime = timeFormatter.format(group.dueAt.time)
    val dueText = if (snoozed) {
      strings.dueTimeSnoozed(formattedTime)
    } else {
      strings.dueTime(formattedTime)
    }
    val publicTitle = strings.medicationsDue(group.doses.size)
    return if (group.doses.size == 1) {
      formatSingleDose(group.doses.single(), formattedTime, dueText, snoozed, publicTitle)
    } else {
      formatMultipleDoses(group.doses, dueText, publicTitle)
    }
  }

  private fun formatSingleDose(
    dose: Dose,
    formattedTime: String,
    dueText: String,
    snoozed: Boolean,
    publicTitle: String,
  ): ReminderNotificationContent {
    val medicationLabel = formatMedicationLabel(dose.medication)
    val amountText = formatAmountWithUnit(dose.amount, dose.medication.unit)
    return ReminderNotificationContent(
      title = strings.oneDoseTitle(medicationLabel),
      collapsedText = strings.oneDoseText(amountText, formattedTime),
      expandedLines = emptyList(),
      subText = if (snoozed) dueText else null,
      publicTitle = publicTitle,
      publicText = dueText,
      takeActionLabel = strings.actionTake,
      snoozeActionLabel = strings.actionSnooze,
      skipActionLabel = strings.actionSkip,
    )
  }

  private fun formatMultipleDoses(
    doses: List<Dose>,
    dueText: String,
    publicTitle: String,
  ): ReminderNotificationContent {
    val collapsedText = doses.joinToString(", ") { formatMedicationLabel(it.medication) }
    val expandedLines = doses.map { dose ->
      strings.doseLine(
        formatMedicationLabel(dose.medication),
        formatAmountWithUnit(dose.amount, dose.medication.unit),
      )
    }
    return ReminderNotificationContent(
      title = publicTitle,
      collapsedText = collapsedText,
      expandedLines = expandedLines,
      subText = dueText,
      publicTitle = publicTitle,
      publicText = dueText,
      takeActionLabel = strings.actionTakeAll,
      snoozeActionLabel = strings.actionSnooze,
      skipActionLabel = strings.actionSkipAll,
    )
  }

  fun formatMedicationLabel(medication: Medication): String {
    val strength = medication.strength?.trim().orEmpty()
    return if (strength.isEmpty()) medication.name else "${medication.name} $strength"
  }
}
