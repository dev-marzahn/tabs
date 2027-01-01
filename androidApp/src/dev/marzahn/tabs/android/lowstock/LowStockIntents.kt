package dev.marzahn.tabs.android.lowstock

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.marzahn.tabs.android.openTabsIntent
import kotlin.time.Instant

internal object LowStockIntents {
  const val ACTION_CHECK = "dev.marzahn.tabs.android.lowstock.ACTION_CHECK"
  const val ACTION_SWIPED_AWAY = "dev.marzahn.tabs.android.lowstock.ACTION_SWIPED_AWAY"
  const val ACTION_SHOW_TODAY = "dev.marzahn.tabs.android.lowstock.ACTION_SHOW_TODAY"

  private const val EXTRA_NOTIFIED_AT = "extra_notified_at"
  private const val REQUEST_CODE = 0
  private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

  fun check(context: Context): PendingIntent = broadcast(context, receiverIntent(context, ACTION_CHECK))

  fun swipedAway(context: Context, notifiedAt: Instant): PendingIntent = broadcast(
    context,
    receiverIntent(context, ACTION_SWIPED_AWAY).putExtra(EXTRA_NOTIFIED_AT, notifiedAt.toString()),
  )

  fun notifiedAt(swipe: Intent): Instant? = swipe.getStringExtra(EXTRA_NOTIFIED_AT)?.let(Instant::parseOrNull)

  fun showToday(context: Context): PendingIntent =
    PendingIntent.getActivity(context, REQUEST_CODE, openTabsIntent(context).setAction(ACTION_SHOW_TODAY), FLAGS)

  private fun receiverIntent(context: Context, action: String): Intent =
    Intent(context, LowStockReceiver::class.java).setAction(action)

  private fun broadcast(context: Context, intent: Intent): PendingIntent =
    PendingIntent.getBroadcast(context, REQUEST_CODE, intent, FLAGS)
}
