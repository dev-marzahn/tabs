package dev.marzahn.tabs.android.backup

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.settings.openSettings
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_empty_restore_backup
import dev.marzahn.tabs.ui.resources.settings_restore_backup
import org.jetbrains.compose.resources.StringResource
import java.io.File

internal fun ComposeTestRule.pickBackupToRestore(file: File, titleOfFirstStep: StringResource) {
  openSettings()
  pickBackup(file, Res.string.settings_restore_backup, titleOfFirstStep)
}

internal fun ComposeTestRule.pickBackupOnEmptyToday(file: File, titleOfFirstStep: StringResource) =
  pickBackup(file, Res.string.home_empty_restore_backup, titleOfFirstStep)

private fun ComposeTestRule.pickBackup(file: File, button: StringResource, titleOfFirstStep: StringResource) =
  whileFilePickerAnswersWith(file, IntentFilter(Intent.ACTION_OPEN_DOCUMENT).apply { addDataType("*/*") }) {
    awaitNode(hasText(text(button))).performScrollTo().performClick()
    awaitNode(hasText(text(titleOfFirstStep)))
  }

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
