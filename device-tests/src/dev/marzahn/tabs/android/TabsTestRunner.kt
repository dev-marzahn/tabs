package dev.marzahn.tabs.android

import android.app.KeyguardManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import androidx.core.os.postDelayed
import androidx.test.runner.AndroidJUnitRunner
import androidx.test.uiautomator.UiDevice
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class TabsTestRunner : AndroidJUnitRunner() {
  @Volatile
  private var threadInCharge = Looper.getMainLooper().thread
  private var onlyListsTests = false

  override fun onCreate(arguments: Bundle) {
    onlyListsTests = arguments.getString("log").toBoolean()
    if (!onlyListsTests) endProcessAfterTimeLimit()
    super.onCreate(arguments)
  }

  private fun endProcessAfterTimeLimit() {
    val watch = HandlerThread("Test time limit").apply { start() }
    Handler(watch.looper).postDelayed(testTimeLimit.inWholeMilliseconds) {
      throw TestTimeLimitException(testTimeLimit, stuckThread = threadInCharge)
    }
  }

  override fun onStart() {
    threadInCharge = Thread.currentThread()
    if (!onlyListsTests) {
      wakeAndUnlockDevice()
      awaitAppAttached()
      awaitSentBroadcasts()
    }
    super.onStart()
  }

  private fun awaitAppAttached() = runOnMainSync { }

  private fun wakeAndUnlockDevice() {
    val power = checkNotNull(targetContext.getSystemService(PowerManager::class.java))
    val keyguard = checkNotNull(targetContext.getSystemService(KeyguardManager::class.java))
    if (!power.isInteractive) runShellCommand("input keyevent KEYCODE_WAKEUP")
    if (keyguard.isDeviceSecure) clearPinOfEndedTest()
    if (keyguard.isKeyguardLocked) runShellCommand("wm dismiss-keyguard")
    val isReady = UiDevice.getInstance(this).wait(
      { power.isInteractive && !keyguard.isKeyguardLocked },
      unlockTimeoutMillis,
    )
    check(isReady) {
      "Timed out waiting for an awake, unlocked device: " +
        "isInteractive=${power.isInteractive}, isKeyguardLocked=${keyguard.isKeyguardLocked}"
    }
  }

  private fun clearPinOfEndedTest() {
    clearTestPin()
    replaceLockScreenThatStillAsksForPin()
  }

  private fun replaceLockScreenThatStillAsksForPin() {
    runShellCommand("input keyevent KEYCODE_SLEEP")
    runShellCommand("input keyevent KEYCODE_WAKEUP")
    runShellCommand("wm dismiss-keyguard")
  }

  private companion object {
    val testTimeLimit = 6.minutes
    const val unlockTimeoutMillis = 10_000L
  }
}

private class TestTimeLimitException(limit: Duration, stuckThread: Thread) :
  RuntimeException("Still running after $limit, with \"${stuckThread.name}\" at the lines below") {
  init {
    stackTrace = stuckThread.stackTrace
  }
}
