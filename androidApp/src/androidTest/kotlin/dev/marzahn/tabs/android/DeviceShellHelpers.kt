package dev.marzahn.tabs.android

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread

internal const val TEST_PIN = "1234"

private const val SHELL_COMMAND_TIMEOUT_SECONDS = 30L

internal fun runShellCommand(command: String): String {
  val output = FutureTask {
    val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
  }
  thread(name = command, isDaemon = true, block = output::run)
  return try {
    output.get(SHELL_COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
  } catch (timeout: TimeoutException) {
    throw AssertionError("\"$command\" was still running after $SHELL_COMMAND_TIMEOUT_SECONDS s", timeout)
  } catch (failure: ExecutionException) {
    val thrownByCommand = checkNotNull(failure.cause)
    thrownByCommand.addSuppressed(failure)
    throw thrownByCommand
  }
}

internal fun setTestPin() = runShellCommand("locksettings set-pin $TEST_PIN")

internal fun clearTestPin() = runShellCommand("locksettings clear --old $TEST_PIN")

internal fun grantExactAlarms(context: Context) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    runShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow")
  }
}

internal fun grantNotifications(context: Context) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    InstrumentationRegistry.getInstrumentation().uiAutomation
      .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
  }
}
