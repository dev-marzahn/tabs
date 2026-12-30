package dev.marzahn.tabs.android.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.marzahn.tabs.android.MainActivity
import kotlinx.datetime.LocalDateTime

data class ShownReminder(val dueAt: LocalDateTime, val restoreId: Int)

object ReminderIntents {
  const val ACTION_ALARM_FIRED = "dev.marzahn.tabs.android.reminders.ACTION_ALARM_FIRED"
  const val ACTION_TAKE_ALL = "dev.marzahn.tabs.android.reminders.ACTION_TAKE_ALL"
  const val ACTION_SNOOZE = "dev.marzahn.tabs.android.reminders.ACTION_SNOOZE"
  const val ACTION_SKIP_ALL = "dev.marzahn.tabs.android.reminders.ACTION_SKIP_ALL"
  const val ACTION_DISMISSED = "dev.marzahn.tabs.android.reminders.ACTION_DISMISSED"
  const val ACTION_DISMISSED_BEFORE_UNLOCK = "dev.marzahn.tabs.android.reminders.ACTION_DISMISSED_BEFORE_UNLOCK"

  const val EXTRA_SCHEDULED_FIRE_AT_MILLIS = "extra_scheduled_fire_at_millis"
  const val EXTRA_DUE_AT_ISO = "extra_due_at_iso"
  const val EXTRA_RESTORE_ID = "extra_restore_id"

  private const val ALARM_REQUEST_CODE = 100
  private const val SHOW_APP_REQUEST_CODE = 101
  private const val NOTIFICATION_ID_MASK = 0x0FFFFFFF
  private const val NOTIFICATION_ID_OFFSET = 1000
  private const val REQUEST_CODE_STRIDE = 5
  private const val OFFSET_OPEN = 0
  private const val OFFSET_TAKE_ALL = 1
  private const val OFFSET_SNOOZE = 2
  private const val OFFSET_SKIP_ALL = 3
  private const val OFFSET_DISMISSED = 4

  private const val PENDING_INTENT_FLAGS =
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

  private const val EXISTING_PENDING_INTENT_FLAGS =
    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE

  fun notificationId(dueAt: LocalDateTime): Int =
    (dueAt.toString().hashCode() and NOTIFICATION_ID_MASK) + NOTIFICATION_ID_OFFSET

  fun alarmPendingIntent(context: Context, scheduledFireAtMillis: Long): PendingIntent {
    val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
      action = ACTION_ALARM_FIRED
      putExtra(EXTRA_SCHEDULED_FIRE_AT_MILLIS, scheduledFireAtMillis)
    }
    return PendingIntent.getBroadcast(
      context,
      ALARM_REQUEST_CODE,
      intent,
      PENDING_INTENT_FLAGS,
    )
  }

  fun existingAlarmPendingIntent(context: Context): PendingIntent? =
    PendingIntent.getBroadcast(
      context,
      ALARM_REQUEST_CODE,
      Intent(context, ReminderAlarmReceiver::class.java).setAction(ACTION_ALARM_FIRED),
      EXISTING_PENDING_INTENT_FLAGS,
    )

  fun showAppPendingIntent(context: Context): PendingIntent =
    PendingIntent.getActivity(
      context,
      SHOW_APP_REQUEST_CODE,
      openTabsIntent(context),
      PENDING_INTENT_FLAGS,
    )

  fun openDoseAnswerPendingIntent(context: Context, dueAt: LocalDateTime): PendingIntent =
    activityPendingIntent(openTabsIntent(context), context, dueAt)

  fun actionPendingIntent(
    context: Context,
    action: String,
    reminder: ShownReminder,
  ): PendingIntent {
    val offset = when (action) {
      ACTION_TAKE_ALL -> OFFSET_TAKE_ALL
      ACTION_SNOOZE -> OFFSET_SNOOZE
      ACTION_SKIP_ALL -> OFFSET_SKIP_ALL
      ACTION_DISMISSED -> OFFSET_DISMISSED
      else -> error("Unknown reminder action")
    }
    val intent = actionIntent(context, action, reminder.dueAt).putExtra(EXTRA_RESTORE_ID, reminder.restoreId)
    return actionPendingIntent(context, reminder.dueAt, offset, intent)
  }

  fun openOnceUnlockedPendingIntent(context: Context, dueAt: LocalDateTime): PendingIntent =
    activityPendingIntent(
      Intent(context, OpenOnceUnlockedActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      context,
      dueAt,
    )

  fun dismissedBeforeUnlockPendingIntent(context: Context, dueAt: LocalDateTime): PendingIntent =
    actionPendingIntent(context, dueAt, OFFSET_DISMISSED, actionIntent(context, ACTION_DISMISSED_BEFORE_UNLOCK, dueAt))

  private fun activityPendingIntent(intent: Intent, context: Context, dueAt: LocalDateTime): PendingIntent =
    PendingIntent.getActivity(
      context,
      requestCode(dueAt, OFFSET_OPEN),
      intent.putExtra(EXTRA_DUE_AT_ISO, dueAt.toString()),
      PENDING_INTENT_FLAGS,
    )

  private fun actionPendingIntent(
    context: Context,
    dueAt: LocalDateTime,
    offset: Int,
    intent: Intent,
  ): PendingIntent = PendingIntent.getBroadcast(
    context,
    requestCode(dueAt, offset),
    intent,
    PENDING_INTENT_FLAGS,
  )

  private fun requestCode(dueAt: LocalDateTime, offset: Int): Int =
    notificationId(dueAt) * REQUEST_CODE_STRIDE + offset
}

private fun actionIntent(context: Context, action: String, dueAt: LocalDateTime): Intent =
  Intent(context, ReminderActionReceiver::class.java)
    .setAction(action)
    .putExtra(ReminderIntents.EXTRA_DUE_AT_ISO, dueAt.toString())

internal fun openTabsIntent(context: Context) =
  Intent(context, MainActivity::class.java).setFlags(
    Intent.FLAG_ACTIVITY_NEW_TASK or
      Intent.FLAG_ACTIVITY_CLEAR_TOP or
      Intent.FLAG_ACTIVITY_SINGLE_TOP,
  )
