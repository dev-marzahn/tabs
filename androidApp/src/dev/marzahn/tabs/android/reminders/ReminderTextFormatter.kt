package dev.marzahn.tabs.android.reminders

import android.content.Context
import dev.marzahn.tabs.android.R
import dev.marzahn.tabs.logic.model.ReminderGroup
import dev.marzahn.tabs.ui.common.englishTextForCount
import dev.marzahn.tabs.ui.common.formatClockTime

interface ReminderStrings {
  fun medicationsDue(count: Int): String
  fun dueTime(formattedTime: String): String
  fun dueTimeSnoozed(formattedTime: String): String
  fun namedDose(medication: String, amount: String): String
  fun moreDoses(count: Int): String
  val actionTakeAll: String
  val actionTake: String
  val actionSnooze: String
  val actionSkipAll: String
  val actionSkip: String
}

class AndroidReminderStrings(
  private val context: Context,
) : ReminderStrings {
  override fun medicationsDue(count: Int): String = context.getString(
    englishTextForCount(
      count,
      one = R.string.reminder_medications_due_one,
      more = R.string.reminder_medications_due_more,
    ),
    count.toString(),
  )

  override fun dueTime(formattedTime: String): String =
    context.getString(R.string.reminder_due_time, formattedTime)

  override fun dueTimeSnoozed(formattedTime: String): String =
    context.getString(R.string.reminder_due_time_snoozed, formattedTime)

  override fun namedDose(medication: String, amount: String): String =
    context.getString(R.string.reminder_named_dose, medication, amount)

  override fun moreDoses(count: Int): String =
    context.getString(R.string.reminder_more_doses, count.toString())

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
  val namedDoses: NamedDoses?,
)

class ReminderTextFormatter(
  private val strings: ReminderStrings,
) {
  fun format(
    group: ReminderGroup,
    snoozed: Boolean,
    is24Hour: Boolean,
    areNamesShown: Boolean,
    fontScale: Float,
  ): ReminderNotificationContent {
    val formattedTime = formatClockTime(group.dueAt.time, is24Hour = is24Hour)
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
      namedDoses = if (areNamesShown) strings.nameDoses(dueText, group.doses, fontScale) else null,
    )
  }
}
