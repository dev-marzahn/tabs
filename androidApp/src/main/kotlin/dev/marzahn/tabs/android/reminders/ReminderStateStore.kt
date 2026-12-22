package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import dev.marzahn.tabs.logic.reminders.ActiveReminders
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.time.Instant

@Serializable
data class ActiveReminder(
  val dueAt: LocalDateTime,
  val phase: ReminderPhase,
  val isSnoozed: Boolean = false,
  val shownDoseCount: Int = 0,
)

@Serializable
data class RestoreMark(
  val restoreId: Int = 0,
  val resetStep: ResetStep? = null,
) {
  companion object {
    fun forNewReset() = RestoreMark(Random.nextInt(1, Int.MAX_VALUE), ResetStep.ClearOldReminders)
  }
}

@Serializable
sealed interface ResetStep {
  @Serializable
  @SerialName("clear")
  data object ClearOldReminders : ResetStep

  @Serializable
  @SerialName("set")
  data class SetReminders(val caughtUpTo: Instant) : ResetStep
}

interface ReminderStateStore : ActiveReminders {
  fun readAll(): List<ActiveReminder>
  fun writeAll(reminders: List<ActiveReminder>)
  fun readMark(): RestoreMark
  fun writeMark(mark: RestoreMark)
  suspend fun saveDurably(mark: RestoreMark, reminders: List<ActiveReminder>)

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
  fun readRawMark(): String?
  fun writeRawMark(value: String)
  fun commit(rawMark: String, rawReminders: String): Boolean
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

  override fun readRawMark(): String? = prefs.getString(KEY_RESTORE_MARK, null)

  override fun writeRawMark(value: String) {
    prefs.edit { putString(KEY_RESTORE_MARK, value) }
  }

  override fun commit(rawMark: String, rawReminders: String): Boolean =
    prefs.edit()
      .putString(KEY_RESTORE_MARK, rawMark)
      .putString(KEY_ACTIVE_REMINDERS, rawReminders)
      .commit()

  private companion object {
    const val PREFS_NAME = "tabs_reminders"
    const val KEY_ACTIVE_REMINDERS = "active_reminders"
    const val KEY_RESTORE_MARK = "restore_mark"
  }
}

class SharedPreferencesReminderStateStore internal constructor(
  private val storage: ReminderStateStorage,
  private val onCorruptState: () -> Unit,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ReminderStateStore {
  constructor(context: Context) : this(
    storage = SharedPreferencesReminderStateStorage(context),
    onCorruptState = { Log.w(TAG, "Resetting unreadable reminder state") },
  )

  private val json = Json { ignoreUnknownKeys = true }

  override fun readAll(): List<ActiveReminder> {
    val raw = storage.readRaw() ?: return emptyList()
    return decodeOrNull<List<ActiveReminder>>(raw) ?: run {
      storage.clear()
      onCorruptState()
      emptyList()
    }
  }

  private inline fun <reified State> decodeOrNull(raw: String): State? =
    try {
      json.decodeFromString<State>(raw)
    } catch (_: IllegalArgumentException) {
      null
    }

  override fun writeAll(reminders: List<ActiveReminder>) {
    storage.writeRaw(json.encodeToString(reminders))
  }

  override fun readMark(): RestoreMark {
    val raw = storage.readRawMark() ?: return RestoreMark()
    return decodeOrNull<RestoreMark>(raw) ?: RestoreMark.forNewReset().also { mark ->
      writeMark(mark)
      onCorruptState()
    }
  }

  override fun writeMark(mark: RestoreMark) {
    storage.writeRawMark(json.encodeToString(mark))
  }

  override suspend fun saveDurably(mark: RestoreMark, reminders: List<ActiveReminder>) = withContext(dispatcher) {
    check(storage.commit(json.encodeToString(mark), json.encodeToString(reminders))) {
      "The reminder state could not be saved"
    }
  }

  private companion object {
    const val TAG = "ReminderStateStore"
  }
}
