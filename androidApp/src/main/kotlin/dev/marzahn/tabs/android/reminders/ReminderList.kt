package dev.marzahn.tabs.android.reminders

import android.util.Log
import dev.marzahn.tabs.android.DurableFile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import kotlin.time.Instant

@Serializable
data class ListedReminder(
  val dueAt: LocalDateTime,
  val dosesMissedAt: List<LocalDateTime>,
  val status: ListedStatus,
)

@Serializable
sealed interface ListedStatus {
  @Serializable
  @SerialName("notShownYet")
  data object NotShownYet : ListedStatus

  @Serializable
  @SerialName("shown")
  data class Shown(val nextRepeatAt: Instant?) : ListedStatus

  @Serializable
  @SerialName("snoozed")
  data class Snoozed(val until: Instant) : ListedStatus

  @Serializable
  @SerialName("staysAway")
  data object StaysAway : ListedStatus
}

interface ReminderList {
  suspend fun read(): List<ListedReminder>
  suspend fun write(reminders: List<ListedReminder>)
}

class FileReminderList internal constructor(
  directory: File,
  private val onFailure: (String) -> Unit,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ReminderList {
  constructor(directory: File) : this(directory, onFailure = { Log.w("ReminderList", it) })

  private val file = DurableFile(directory, "reminder-list.json")

  override suspend fun read(): List<ListedReminder> = withContext(dispatcher) {
    try {
      file.readTextIfThere()?.let { Json.decodeFromString<List<ListedReminder>>(it) }.orEmpty()
    } catch (_: IOException) {
      unreadable()
    } catch (_: IllegalArgumentException) {
      unreadable()
    }
  }

  override suspend fun write(reminders: List<ListedReminder>) = withContext(dispatcher) {
    if (!file.replaceText(Json.encodeToString(reminders))) onFailure("The reminder list could not be saved")
  }

  private fun unreadable(): List<ListedReminder> {
    onFailure("The reminder list could not be read")
    return emptyList()
  }
}
