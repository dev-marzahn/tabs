package dev.marzahn.tabs.logic.reminders

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
sealed interface ReminderPhase {
  val nextTriggerAt: Instant?
  val isVisible: Boolean

  @Serializable
  @SerialName("repeating")
  data class Repeating(
    val repeatsSent: Int,
    val nextRepeatAt: Instant,
  ) : ReminderPhase {
    override val nextTriggerAt: Instant
      get() = nextRepeatAt

    override val isVisible: Boolean
      get() = true
  }

  @Serializable
  @SerialName("snoozed")
  data class Snoozed(
    val wakeAt: Instant,
  ) : ReminderPhase {
    override val nextTriggerAt: Instant
      get() = wakeAt

    override val isVisible: Boolean
      get() = false
  }

  @Serializable
  @SerialName("silent")
  data object Silent : ReminderPhase {
    override val nextTriggerAt: Instant?
      get() = null

    override val isVisible: Boolean
      get() = true
  }

  fun advanceAfterFire(nextRepeatAt: Instant, maxRepeats: Int): ReminderPhase = when (this) {
    is Snoozed -> Repeating(
      repeatsSent = 0,
      nextRepeatAt = nextRepeatAt,
    )
    is Repeating -> {
      val nextRepeatsSent = repeatsSent + 1
      if (nextRepeatsSent < maxRepeats) {
        copy(repeatsSent = nextRepeatsSent, nextRepeatAt = nextRepeatAt)
      } else {
        Silent
      }
    }
    Silent -> Silent
  }
}
