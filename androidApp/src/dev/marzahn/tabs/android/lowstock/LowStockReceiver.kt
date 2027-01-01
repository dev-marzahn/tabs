package dev.marzahn.tabs.android.lowstock

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.marzahn.tabs.android.workInBackground
import dev.marzahn.tabs.logic.stock.LowStockNotification

class LowStockReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) = when (intent?.action) {
    LowStockIntents.ACTION_CHECK -> workOnNotification { update() }
    LowStockIntents.ACTION_SWIPED_AWAY -> onSwipedAway(intent)
    Intent.ACTION_BOOT_COMPLETED,
    Intent.ACTION_MY_PACKAGE_REPLACED,
    NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED,
    NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED,
    -> workOnNotification { updateAndShowIfMissing() }
    else -> Unit
  }

  private fun onSwipedAway(swipe: Intent) {
    val notifiedAt = LowStockIntents.notifiedAt(swipe) ?: return
    workOnNotification { onSwipedAway(notifiedAt) }
  }

  private fun workOnNotification(work: suspend LowStockNotification.() -> Unit) =
    workInBackground { it.get<LowStockNotification>().work() }
}
