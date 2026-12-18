package dev.marzahn.tabs.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult

sealed interface ReminderSnackbarPrompt {
  data class Success(val message: String) : ReminderSnackbarPrompt

  data class RetryableFailure(
    val message: String,
    val retryLabel: String,
  ) : ReminderSnackbarPrompt
}

data class ReminderSnackbarCallbacks(
  val onRetryReminder: suspend () -> Boolean,
  val onRetrySucceeded: () -> Unit = {},
  val onFinished: () -> Unit,
)

@Suppress("LongParameterList")
suspend fun runReminderSnackbar(
  reminderScheduledInitially: Boolean,
  currentSuccessMessage: () -> String?,
  failedMessage: String,
  retryLabel: String,
  show: suspend (ReminderSnackbarPrompt) -> SnackbarResult,
  callbacks: ReminderSnackbarCallbacks,
) {
  var reminderScheduled = reminderScheduledInitially
  while (true) {
    val prompt = if (reminderScheduled) {
      ReminderSnackbarPrompt.Success(message = currentSuccessMessage() ?: return)
    } else {
      ReminderSnackbarPrompt.RetryableFailure(
        message = failedMessage,
        retryLabel = retryLabel,
      )
    }
    val result = show(prompt)
    if (!reminderScheduled && result == SnackbarResult.ActionPerformed) {
      reminderScheduled = callbacks.onRetryReminder()
      if (reminderScheduled) {
        callbacks.onRetrySucceeded()
      }
    } else {
      callbacks.onFinished()
      break
    }
  }
}

suspend fun SnackbarHostState.showReminderSnackbar(
  prompt: ReminderSnackbarPrompt,
): SnackbarResult = when (prompt) {
  is ReminderSnackbarPrompt.Success -> showSnackbar(
    message = prompt.message,
    actionLabel = null,
    withDismissAction = false,
    duration = SnackbarDuration.Short,
  )
  is ReminderSnackbarPrompt.RetryableFailure -> showSnackbar(
    message = prompt.message,
    actionLabel = prompt.retryLabel,
    withDismissAction = true,
    duration = SnackbarDuration.Indefinite,
  )
}
