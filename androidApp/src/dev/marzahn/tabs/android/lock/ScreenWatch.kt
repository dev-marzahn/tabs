package dev.marzahn.tabs.android.lock

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import dev.marzahn.tabs.logic.lock.BiometricAppLock

class ScreenWatch(
  private val context: Context,
  private val lock: BiometricAppLock,
) : DefaultLifecycleObserver {
  private val power = context.getSystemService(PowerManager::class.java)
  private var activitiesOnScreen = 0
  private val screenOff = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) = lock.lock()
  }

  override fun onStart(owner: LifecycleOwner) {
    activitiesOnScreen++
    if (activitiesOnScreen > 1) return
    lock.cameOnScreen()
    context.registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
  }

  override fun onStop(owner: LifecycleOwner) {
    activitiesOnScreen--
    if (activitiesOnScreen > 0) return
    context.unregisterReceiver(screenOff)
    if (!power.isInteractive) lock.lock()
    if (!owner.isBeingTurned()) lock.wentOffScreen()
  }

  private fun LifecycleOwner.isBeingTurned() = this is Activity && isChangingConfigurations
}
