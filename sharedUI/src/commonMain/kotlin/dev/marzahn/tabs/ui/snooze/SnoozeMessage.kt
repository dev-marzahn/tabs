package dev.marzahn.tabs.ui.snooze

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.englishTextForCount
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.snooze_already_answered_more
import dev.marzahn.tabs.ui.resources.snooze_already_answered_one
import dev.marzahn.tabs.ui.resources.snooze_already_missed
import dev.marzahn.tabs.ui.resources.snooze_done
import dev.marzahn.tabs.ui.resources.snooze_done_for_some_more
import dev.marzahn.tabs.ui.resources.snooze_done_for_some_one
import dev.marzahn.tabs.ui.resources.snooze_done_title
import dev.marzahn.tabs.ui.resources.snooze_failed
import dev.marzahn.tabs.ui.resources.snooze_failed_body
import dev.marzahn.tabs.ui.resources.snooze_failed_title
import dev.marzahn.tabs.ui.resources.snooze_missed_at
import dev.marzahn.tabs.ui.resources.snooze_missed_before
import dev.marzahn.tabs.ui.resources.snooze_too_late_more
import dev.marzahn.tabs.ui.resources.snooze_too_late_one
import dev.marzahn.tabs.ui.resources.snooze_too_late_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal sealed interface SnoozeMessage {
  data class PassingSnackbar(val text: String) : SnoozeMessage

  data class SnackbarUntilClosed(val text: String) : SnoozeMessage

  data class Dialog(val title: String, val paragraphs: List<String>) : SnoozeMessage
}

internal class NextSnoozeMessage(val notice: SnoozeNotice, val message: SnoozeMessage)

@Composable
internal fun List<SnoozeNotice>.nextMessage(is24Hour: Boolean): NextSnoozeMessage? {
  val notice = firstOrNull { !it.isFailure } ?: lastOrNull() ?: return null
  return NextSnoozeMessage(notice, snoozeMessage(notice.result, is24Hour))
}

@Composable
internal fun snoozeMessage(result: SnoozeResult, is24Hour: Boolean): SnoozeMessage = when (result) {
  is SnoozeResult.AlreadyAnswered -> alreadyAnsweredMessage(result)
  is SnoozeResult.Failed -> failedMessage(result)
  is SnoozeResult.TooLate -> tooLateMessage(result, is24Hour)
  is SnoozeResult.Snoozed -> snoozedMessage(result, is24Hour)
}

@Composable
private fun alreadyAnsweredMessage(result: SnoozeResult.AlreadyAnswered): SnoozeMessage {
  val text = englishTextForCount(
    result.doseCount,
    one = Res.string.snooze_already_answered_one,
    more = Res.string.snooze_already_answered_more,
  )
  return SnoozeMessage.PassingSnackbar(stringResource(text))
}

@Composable
private fun failedMessage(result: SnoozeResult.Failed): SnoozeMessage {
  if (result.alreadyMissed.isEmpty()) return SnoozeMessage.SnackbarUntilClosed(stringResource(Res.string.snooze_failed))
  return dialog(
    Res.string.snooze_failed_title,
    result.alreadyMissed,
    listOf(stringResource(Res.string.snooze_failed_body)),
  )
}

@Composable
private fun tooLateMessage(result: SnoozeResult.TooLate, is24Hour: Boolean): SnoozeMessage {
  val answerUntil = englishTextForCount(
    result.stillDue.size,
    one = Res.string.snooze_too_late_one,
    more = Res.string.snooze_too_late_more,
  )
  return dialog(
    Res.string.snooze_too_late_title,
    result.alreadyMissed,
    missedSoon(answerUntil, result.stillDue, is24Hour),
  )
}

@Composable
private fun snoozedMessage(result: SnoozeResult.Snoozed, is24Hour: Boolean): SnoozeMessage {
  val backAt = formatClockTime(result.backAt, is24Hour)
  if (result.missedBefore.isEmpty() && result.alreadyMissed.isEmpty()) {
    return SnoozeMessage.PassingSnackbar(stringResource(Res.string.snooze_done, backAt))
  }
  val backForSome = englishTextForCount(
    result.dosesDueThen,
    one = Res.string.snooze_done_for_some_one,
    more = Res.string.snooze_done_for_some_more,
  )
  return dialog(
    Res.string.snooze_done_title,
    result.alreadyMissed,
    listOf(stringResource(backForSome, backAt)),
    missedSoon(Res.string.snooze_missed_before, result.missedBefore, is24Hour),
  )
}

@Composable
private fun dialog(
  title: StringResource,
  alreadyMissed: List<String>,
  vararg paragraphs: List<String>,
): SnoozeMessage = SnoozeMessage.Dialog(
  title = stringResource(title),
  paragraphs = paragraphs.asList().flatten() + listParagraph(Res.string.snooze_already_missed, alreadyMissed),
)

@Composable
private fun missedSoon(heading: StringResource, doses: List<DoseMissedSoon>, is24Hour: Boolean): List<String> =
  listParagraph(
    heading,
    doses.map { stringResource(Res.string.snooze_missed_at, it.medication, formatClockTime(it.missedAt, is24Hour)) },
  )

@Composable
private fun listParagraph(heading: StringResource, lines: List<String>): List<String> =
  if (lines.isEmpty()) emptyList() else listOf((listOf(stringResource(heading)) + lines).joinToString("\n"))
