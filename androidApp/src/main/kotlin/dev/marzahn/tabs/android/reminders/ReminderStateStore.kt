package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import dev.marzahn.tabs.logic.reminders.ActiveReminders
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
data class ActiveReminder(
  val dueAt: LocalDateTime,
  val phase: ReminderPhase,
  val isSnoozed: Boolean = false,
  val shownDoseCount: Int = 0,
)

interface ReminderStateStore : ActiveReminders {
  fun readAll(): List<ActiveReminder>
  fun writeAll(reminders: List<ActiveReminder>)

  override fun showingDueTimes(): Set<LocalDateTime> =
    readAll()
      .asSequence()
      .filter { it.phase.isVisible }
      .map { it.dueAt }
      .toSet()
}

internal interface ReminderStateStorage {
  fun readRaw(): String?
  fun writeRaw(value: String)
  fun clear()
}

private class SharedPreferencesReminderStateStorage(
  context: Context,
) : ReminderStateStorage {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  override fun readRaw(): String? = prefs.getString(KEY_ACTIVE_REMINDERS, null)

  override fun writeRaw(value: String) {
    prefs.edit { putString(KEY_ACTIVE_REMINDERS, value) }
  }

  override fun clear() {
    prefs.edit { remove(KEY_ACTIVE_REMINDERS) }
  }

  private companion object {
    const val PREFS_NAME = "tabs_reminders"
    const val KEY_ACTIVE_REMINDERS = "active_reminders"
  }
}

class SharedPreferencesReminderStateStore internal constructor(
  private val storage: ReminderStateStorage,
  private val onCorruptState: () -> Unit,
) : ReminderStateStore {
  constructor(context: Context) : this(
    storage = SharedPreferencesReminderStateStorage(context),
    onCorruptState = { Log.w(TAG, "Resetting unreadable reminder state") },
  )

  private val json = Json { ignoreUnknownKeys = true }

  override fun readAll(): List<ActiveReminder> {
    val raw = storage.readRaw() ?: return emptyList()
    return try {
      json.decodeFromString<List<ActiveReminder>>(raw)
    } catch (_: SerializationException) {
      resetCorruptState()
    } catch (_: IllegalArgumentException) {
      resetCorruptState()
    }
  }

  private fun resetCorruptState(): List<ActiveReminder> {
    storage.clear()
    onCorruptState()
    return emptyList()
  }

  override fun writeAll(reminders: List<ActiveReminder>) {
    storage.writeRaw(json.encodeToString(reminders))
  }

  private companion object {
    const val TAG = "ReminderStateStore"
  }
}
