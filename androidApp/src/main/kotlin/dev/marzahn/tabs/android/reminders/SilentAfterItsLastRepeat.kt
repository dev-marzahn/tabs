package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.decodeStructure
import kotlin.time.Instant

internal object SilentAfterItsLastRepeat : DeserializationStrategy<ReminderPhase> {
  override val descriptor: SerialDescriptor = buildClassSerialDescriptor("silent")

  override fun deserialize(decoder: Decoder): ReminderPhase = decoder.decodeStructure(descriptor) {
    ReminderPhase.Repeating(repeatsSent = 0, nextRepeatAt = Instant.DISTANT_PAST)
  }
}
