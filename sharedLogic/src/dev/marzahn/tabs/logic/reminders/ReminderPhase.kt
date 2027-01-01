package dev.marzahn.tabs.logic.reminders

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
sealed interface ReminderPhase {
  val nextTriggerAt: Instant
  val isVisible: Boolean

  @Serializable
  @SerialName("repeating")
  data class Repeating(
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
}
