package dev.marzahn.tabs.android.lowstock

import android.app.AlarmManager
import android.content.Context
import dev.marzahn.tabs.logic.stock.LowStockAlarm
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class AndroidLowStockAlarm(private val context: Context) : LowStockAlarm {
  private val alarmManager = requireNotNull(context.getSystemService(AlarmManager::class.java))

  override fun set(at: Instant) = alarmManager.setWindow(
    AlarmManager.RTC_WAKEUP,
    at.toEpochMilliseconds(),
    SHORTEST_WINDOW_ANDROID_KEEPS.inWholeMilliseconds,
    LowStockIntents.check(context),
  )

  private companion object {
    val SHORTEST_WINDOW_ANDROID_KEEPS = 10.minutes
  }
}
