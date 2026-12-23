package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.reminders.ReminderNames
import dev.marzahn.tabs.logic.reminders.ShownReminders
import dev.marzahn.tabs.logic.reminders.tryRefresh
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

class FileReminderNames(
  private val directory: File,
  private val shownReminders: Lazy<ShownReminders>,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ReminderNames {
  private val existsWhileShown = File(directory, "names-in-reminders")
  private val _areShown = MutableStateFlow(existsWhileShown.exists())
  private val changing = Mutex()

  override val areShown: StateFlow<Boolean> = _areShown.asStateFlow()

  override suspend fun setShown(shown: Boolean): Boolean = withContext(NonCancellable + dispatcher) {
    changing.withLock {
      val kept = keep(shown)
      if (kept) {
        _areShown.value = shown
        shownReminders.value.tryRefresh()
      }
      kept
    }
  }

  private fun keep(shown: Boolean): Boolean {
    val kept = write(shown)
    if (!kept) write(_areShown.value)
    return kept
  }

  private fun write(shown: Boolean): Boolean = try {
    if (shown) existsWhileShown.createNewFile() else existsWhileShown.delete()
    directory.syncToDisk()
    existsWhileShown.exists() == shown
  } catch (_: IOException) {
    false
  }
}

private fun File.syncToDisk() = FileChannel.open(toPath(), StandardOpenOption.READ).use { it.force(true) }
