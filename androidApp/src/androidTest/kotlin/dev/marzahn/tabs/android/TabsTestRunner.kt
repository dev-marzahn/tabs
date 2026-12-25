package dev.marzahn.tabs.android

import android.app.KeyguardManager
import android.os.PowerManager
import androidx.test.runner.AndroidJUnitRunner
import androidx.test.uiautomator.UiDevice

class TabsTestRunner : AndroidJUnitRunner() {
  override fun onStart() {
    val power = checkNotNull(targetContext.getSystemService(PowerManager::class.java))
    val keyguard = checkNotNull(targetContext.getSystemService(KeyguardManager::class.java))
    if (!power.isInteractive) runShellCommand("input keyevent KEYCODE_WAKEUP")
    if (keyguard.isKeyguardLocked) runShellCommand("wm dismiss-keyguard")
    val isReady = UiDevice.getInstance(this).wait(
      { power.isInteractive && !keyguard.isKeyguardLocked },
      unlockTimeoutMillis,
    )
    check(isReady) {
      "Timed out waiting for an awake, unlocked device: " +
        "isInteractive=${power.isInteractive}, isKeyguardLocked=${keyguard.isKeyguardLocked}"
    }
    super.onStart()
  }

  private companion object {
    const val unlockTimeoutMillis = 10_000L
  }
}
