package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.text.format.DateFormat
import dev.marzahn.tabs.android.R
import dev.marzahn.tabs.logic.model.ReminderGroup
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
    val singleDose = group.doses.size == 1
    return ReminderNotificationContent(
      publicTitle = strings.medicationsDue(group.doses.size),
      publicText = dueText,
      takeActionLabel = if (singleDose) strings.actionTake else strings.actionTakeAll,
      snoozeActionLabel = strings.actionSnooze,
      skipActionLabel = if (singleDose) strings.actionSkip else strings.actionSkipAll,
    )
  }
}
