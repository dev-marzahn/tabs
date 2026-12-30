package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import dev.marzahn.tabs.android.editAndCommit
import dev.marzahn.tabs.logic.backup.PassedDoses
import dev.marzahn.tabs.logic.reminders.ActiveReminders
import dev.marzahn.tabs.logic.reminders.ReminderPhase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.IllegalTimeZoneException
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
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
  val remindersFrom: Instant = Instant.DISTANT_PAST,
) {
  companion object {
    fun forNewReset(passedDoses: PassedDoses) = RestoreMark(
      restoreId = Random.nextInt(1, Int.MAX_VALUE),
      resetStep = ResetStep.ClearOldReminders,
      remindersFrom = when (passedDoses) {
        PassedDoses.RemindedOfOnce -> Instant.DISTANT_PAST
        PassedDoses.NeverRemindedOf -> Instant.DISTANT_FUTURE
      },
    )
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

data class ZonedInstant(val at: Instant, val zone: TimeZone)

interface ReminderStateStore : ActiveReminders {
  fun readAll(): List<ActiveReminder>
  fun writeAll(reminders: List<ActiveReminder>)
  fun readMark(): RestoreMark
  fun writeMark(mark: RestoreMark)
  fun readNextAlarm(): ZonedInstant?
  fun writeNextAlarm(alarm: ZonedInstant?)
  fun readTakenOverChange(): Int?
  fun writeTakenOverChange(changeId: Int)
  suspend fun saveDurably(mark: RestoreMark, reminders: List<ActiveReminder>)
  suspend fun flush()

  override fun showingDueTimes(): Set<LocalDateTime> =
    readAll()
      .asSequence()
      .filter { it.phase.isVisible }
      .map { it.dueAt }
      .toSet()
}

internal data class RawNextAlarm(val atMillis: Long, val zoneId: String?)

internal interface ReminderStateStorage {
  fun readRaw(): String?
  fun writeRaw(value: String)
  fun clear()
  fun readRawMark(): String?
  fun writeRawMark(value: String)
  fun readRawNextAlarm(): RawNextAlarm?
  fun writeRawNextAlarm(value: RawNextAlarm?)
  fun readTakenOverChange(): Int?
  fun writeTakenOverChange(changeId: Int)
  fun commit(rawMark: String, rawReminders: String): Boolean
  fun commitEarlierWrites(): Boolean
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

  override fun readRawNextAlarm(): RawNextAlarm? =
    if (prefs.contains(KEY_NEXT_ALARM)) {
      RawNextAlarm(prefs.getLong(KEY_NEXT_ALARM, 0), prefs.getString(KEY_NEXT_ALARM_ZONE, null))
    } else {
      null
    }

  override fun writeRawNextAlarm(value: RawNextAlarm?) {
    prefs.edit {
      if (value == null) {
        remove(KEY_NEXT_ALARM)
        remove(KEY_NEXT_ALARM_ZONE)
      } else {
        putLong(KEY_NEXT_ALARM, value.atMillis)
        putString(KEY_NEXT_ALARM_ZONE, value.zoneId)
      }
    }
  }

  override fun readTakenOverChange(): Int? =
    if (prefs.contains(KEY_TAKEN_OVER_CHANGE)) prefs.getInt(KEY_TAKEN_OVER_CHANGE, 0) else null

  override fun writeTakenOverChange(changeId: Int) {
    prefs.edit { putInt(KEY_TAKEN_OVER_CHANGE, changeId) }
  }

  override fun commit(rawMark: String, rawReminders: String): Boolean = prefs.editAndCommit {
    putString(KEY_RESTORE_MARK, rawMark)
    putString(KEY_ACTIVE_REMINDERS, rawReminders)
  }

  override fun commitEarlierWrites(): Boolean = prefs.editAndCommit { }

  private companion object {
    const val PREFS_NAME = "tabs_reminders"
    const val KEY_ACTIVE_REMINDERS = "active_reminders"
    const val KEY_RESTORE_MARK = "restore_mark"
    const val KEY_NEXT_ALARM = "next_alarm"
    const val KEY_NEXT_ALARM_ZONE = "next_alarm_zone"
    const val KEY_TAKEN_OVER_CHANGE = "taken_over_change"
  }
}

private val json = Json {
  ignoreUnknownKeys = true
  serializersModule = SerializersModule {
    polymorphicDefaultDeserializer(ReminderPhase::class) { type ->
      SilentAfterItsLastRepeat.takeIf { it.descriptor.serialName == type }
    }
  }
}

private inline fun <reified State> decodeOrNull(raw: String): State? =
  try {
    json.decodeFromString<State>(raw)
  } catch (_: IllegalArgumentException) {
    null
  }

private fun zoneOrNull(id: String): TimeZone? =
  try {
    TimeZone.of(id)
  } catch (_: IllegalTimeZoneException) {
    null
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

  override fun readAll(): List<ActiveReminder> {
    val raw = storage.readRaw() ?: return emptyList()
    return decodeOrNull<List<ActiveReminder>>(raw) ?: run {
      storage.clear()
      onCorruptState()
      emptyList()
    }
  }

  override fun writeAll(reminders: List<ActiveReminder>) {
    storage.writeRaw(json.encodeToString(reminders))
  }

  override fun readMark(): RestoreMark {
    val raw = storage.readRawMark() ?: return RestoreMark()
    return decodeOrNull<RestoreMark>(raw) ?: RestoreMark.forNewReset(PassedDoses.RemindedOfOnce).also { mark ->
      writeMark(mark)
      onCorruptState()
    }
  }

  override fun writeMark(mark: RestoreMark) {
    storage.writeRawMark(json.encodeToString(mark))
  }

  override fun readNextAlarm(): ZonedInstant? = storage.readRawNextAlarm()?.let { raw ->
    ZonedInstant(
      at = Instant.fromEpochMilliseconds(raw.atMillis),
      zone = raw.zoneId?.let(::zoneOrNull) ?: TimeZone.currentSystemDefault(),
    )
  }

  override fun writeNextAlarm(alarm: ZonedInstant?) =
    storage.writeRawNextAlarm(alarm?.let { RawNextAlarm(it.at.toEpochMilliseconds(), it.zone.id) })

  override fun readTakenOverChange(): Int? = storage.readTakenOverChange()

  override fun writeTakenOverChange(changeId: Int) = storage.writeTakenOverChange(changeId)

  override suspend fun saveDurably(mark: RestoreMark, reminders: List<ActiveReminder>) =
    requireSaved { storage.commit(json.encodeToString(mark), json.encodeToString(reminders)) }

  override suspend fun flush() = requireSaved(storage::commitEarlierWrites)

  private suspend fun requireSaved(commit: () -> Boolean) = withContext(dispatcher) {
    check(commit()) { "The reminder state could not be saved" }
  }

  private companion object {
    const val TAG = "ReminderStateStore"
  }
}
