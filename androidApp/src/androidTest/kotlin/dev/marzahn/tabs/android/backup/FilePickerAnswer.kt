package dev.marzahn.tabs.android.backup

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

internal fun whileFilePickerAnswersWith(file: File, request: IntentFilter, block: () -> Unit) {
  val instrumentation = InstrumentationRegistry.getInstrumentation()
  val answer = ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
  val filePicker = instrumentation.addMonitor(request, answer, true)
  try {
    block()
  } finally {
    instrumentation.removeMonitor(filePicker)
  }
}
