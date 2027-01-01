package dev.marzahn.tabs.android.lowstock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import dev.marzahn.tabs.android.R
import dev.marzahn.tabs.android.notifications.AndroidNotificationShade
import dev.marzahn.tabs.android.notifications.NotificationShade
import dev.marzahn.tabs.android.notifications.publicNotificationBuilder
import dev.marzahn.tabs.logic.stock.LowStockNotifier
import dev.marzahn.tabs.logic.stock.ShownLowStock
import dev.marzahn.tabs.ui.common.englishTextForCount

class AndroidLowStockNotifier internal constructor(
  private val context: Context,
  private val shade: NotificationShade,
) : LowStockNotifier {
  constructor(context: Context) : this(context, AndroidNotificationShade(context))

  init {
    shade.ensureChannel(silentChannel())
  }

  override fun show(lowStock: ShownLowStock) {
    if (shade.canPost()) shade.post(NOTIFICATION_ID, notificationOf(lowStock))
  }

  override fun correctIfInShade(lowStock: ShownLowStock) {
    val inShade = shade.active(NOTIFICATION_ID) ?: return
    if (inShade.title() != titleFor(lowStock.medicationCount)) show(lowStock)
  }

  override fun cancel() = shade.cancel(NOTIFICATION_ID)

  private fun titleFor(medicationCount: Int): String = context.getString(
    englishTextForCount(medicationCount, one = R.string.low_stock_title_one, more = R.string.low_stock_title_more),
    medicationCount.toString(),
  )

  private fun notificationOf(lowStock: ShownLowStock): Notification = publicNotificationBuilder(
    context,
    CHANNEL_ID,
    title = titleFor(lowStock.medicationCount),
    text = context.getString(R.string.low_stock_text),
  )
    .setGroup(GROUP_APART_FROM_REMINDERS)
    .setContentIntent(LowStockIntents.showToday(context))
    .setDeleteIntent(LowStockIntents.swipedAway(context, lowStock.notifiedAt))
    .build()

  private fun silentChannel() = NotificationChannel(
    CHANNEL_ID,
    context.getString(R.string.low_stock_channel_name),
    NotificationManager.IMPORTANCE_LOW,
  ).apply {
    description = context.getString(R.string.low_stock_channel_description)
    setSound(null, null)
    enableVibration(false)
  }

  internal companion object {
    const val NOTIFICATION_ID = 1
    const val CHANNEL_ID = "low_stock"
    private const val GROUP_APART_FROM_REMINDERS = "low_stock"
  }
}

private fun Notification.title(): String? = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
