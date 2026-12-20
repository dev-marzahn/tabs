package dev.marzahn.tabs.android

import android.content.Context
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry

internal fun runShellCommand(command: String): String =
  InstrumentationRegistry.getInstrumentation().uiAutomation
    .executeShellCommand(command)
    .let { descriptor ->
      ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
    }

internal fun grantExactAlarms(context: Context) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    runShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow")
  }
}
