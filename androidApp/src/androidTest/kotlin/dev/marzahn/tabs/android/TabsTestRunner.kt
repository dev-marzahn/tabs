package dev.marzahn.tabs.android

import android.app.KeyguardManager
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import androidx.test.runner.AndroidJUnitRunner
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class TabsTestRunner : AndroidJUnitRunner() {
  override fun onStart() {
    val power = checkNotNull(targetContext.getSystemService(PowerManager::class.java))
    val keyguard = checkNotNull(targetContext.getSystemService(KeyguardManager::class.java))
    if (!power.isInteractive) shell("input keyevent KEYCODE_WAKEUP")
    if (keyguard.isKeyguardLocked) shell("wm dismiss-keyguard")
    runBlocking {
      withTimeoutOrNull(unlockTimeoutMillis) {
        while (!power.isInteractive || keyguard.isKeyguardLocked) delay(pollIntervalMillis)
      } ?: error(
        "Timed out waiting for an awake, unlocked device: " +
          "isInteractive=${power.isInteractive}, isKeyguardLocked=${keyguard.isKeyguardLocked}"
      )
    }
    super.onStart()
  }

  private fun shell(command: String) {
    ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command)).use {
      it.readBytes()
    }
  }

  private companion object {
    const val unlockTimeoutMillis = 10_000L
    const val pollIntervalMillis = 50L
  }
}
