package dev.marzahn.tabs.ui.snooze

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.ui.snooze.SnoozeMessage.Dialog
import dev.marzahn.tabs.ui.snooze.SnoozeMessage.PassingSnackbar
import dev.marzahn.tabs.ui.snooze.SnoozeMessage.SnackbarUntilClosed
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SnoozeMessageTest {
  private val examplin = DoseMissedSoon("Examplin 10 mg", LocalTime(8, 0))
  private val placebrin = DoseMissedSoon("Placebrin 1 mg", LocalTime(0, 0))

  @Test
  fun noneLeft() {
    assertMessage(PassingSnackbar("These doses are already answered."), SnoozeResult.AlreadyAnswered(2))
    assertMessage(PassingSnackbar("This dose is already answered."), SnoozeResult.AlreadyAnswered(1))
  }

  @Test
  fun allMissed() = assertMessage(
    Dialog("Too late to snooze", listOf("Already missed:\nExamplin 10 mg\nPlacebrin 1 mg")),
    SnoozeResult.TooLate(stillDue = emptyList(), alreadyMissed = listOf("Examplin 10 mg", "Placebrin 1 mg")),
  )

  @Test
  fun failedWithNoneMissed() = assertMessage(
    SnackbarUntilClosed("Tabs couldn't snooze this reminder, so it may not come back. Try again."),
    SnoozeResult.Failed(alreadyMissed = emptyList()),
  )

  @Test
  fun failedWithSomeMissed() = assertMessage(
    Dialog(
      "Couldn't snooze",
      listOf("The reminder may not come back. Try again.", "Already missed:\nPlacebrin 1 mg"),
    ),
    SnoozeResult.Failed(alreadyMissed = listOf("Placebrin 1 mg")),
  )

  @Test
  fun someDueButNoneAtTheEnd() = assertMessage(
    Dialog(
      "Too late to snooze",
      listOf(
        "The reminder won't come back. You can answer on Today until these doses become missed:\n" +
          "Examplin 10 mg, at 08:00\nPlacebrin 1 mg, at 00:00",
        "Already missed:\nSamplin 5 mg",
      ),
    ),
    SnoozeResult.TooLate(stillDue = listOf(examplin, placebrin), alreadyMissed = listOf("Samplin 5 mg")),
  )

  @Test
  fun oneDueButNotAtTheEnd() = assertMessage(
    Dialog(
      "Too late to snooze",
      listOf(
        "The reminder won't come back. You can answer on Today until this dose becomes missed:\n" +
          "Examplin 10 mg, at 08:00",
      ),
    ),
    SnoozeResult.TooLate(stillDue = listOf(examplin), alreadyMissed = emptyList()),
  )

  @Test
  fun someDueAtTheEndAndOthersMissed() = assertMessage(
    Dialog(
      "Reminder snoozed",
      listOf(
        "It comes back at 00:05 for the doses still due then.",
        "Missed before then:\nPlacebrin 1 mg, at 00:00",
        "Already missed:\nSamplin 5 mg",
      ),
    ),
    SnoozeResult.Snoozed(LocalTime(0, 5), 2, missedBefore = listOf(placebrin), alreadyMissed = listOf("Samplin 5 mg")),
  )

  @Test
  fun oneDueAtTheEndAndAnotherMissedAlready() = assertMessage(
    Dialog(
      "Reminder snoozed",
      listOf("It comes back at 00:05 for the dose still due then.", "Already missed:\nSamplin 5 mg"),
    ),
    SnoozeResult.Snoozed(LocalTime(0, 5), 1, missedBefore = emptyList(), alreadyMissed = listOf("Samplin 5 mg")),
  )

  @Test
  fun allStillDueAtTheEnd() = assertMessage(
    PassingSnackbar("Reminder snoozed. It comes back at 08:42."),
    SnoozeResult.Snoozed(LocalTime(8, 42), 2, missedBefore = emptyList(), alreadyMissed = emptyList()),
  )

  private fun assertMessage(expected: SnoozeMessage, result: SnoozeResult) = runComposeUiTest {
    var message: SnoozeMessage? = null
    setContent { message = snoozeMessage(result, is24Hour = true) }
    waitForIdle()
    assertEquals(expected, message)
  }
}
