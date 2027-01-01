package dev.marzahn.tabs.android.reminders

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager

fun interface FirstUnlock {
  fun hasHappened(): Boolean
}

class AndroidFirstUnlock(context: Context) : FirstUnlock {
  private val userManager = requireNotNull(context.getSystemService(UserManager::class.java))

  override fun hasHappened(): Boolean = userManager.isUserUnlocked
}

internal class UnlockWait(private val application: Application, private val action: () -> Unit) : BroadcastReceiver() {
  private var isOver = false

  fun start(firstUnlock: FirstUnlock) {
    application.registerReceiver(this, IntentFilter(Intent.ACTION_USER_UNLOCKED))
    if (firstUnlock.hasHappened()) end()
  }

  fun cancel() {
    if (isOver) return
    isOver = true
    application.unregisterReceiver(this)
  }

  override fun onReceive(context: Context, intent: Intent) = end()

  private fun end() {
    if (isOver) return
    cancel()
    action()
  }
}

internal fun Application.onceUnlocked(firstUnlock: FirstUnlock, action: () -> Unit): UnlockWait =
  UnlockWait(this, action).also { it.start(firstUnlock) }
