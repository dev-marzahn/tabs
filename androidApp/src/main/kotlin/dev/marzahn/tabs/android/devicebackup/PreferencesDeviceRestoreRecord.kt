package dev.marzahn.tabs.android.devicebackup

import android.content.Context
import android.content.SharedPreferences
import dev.marzahn.tabs.android.editAndCommit
import dev.marzahn.tabs.logic.backup.DeviceRestore
import dev.marzahn.tabs.logic.backup.DeviceRestoreRecord
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.time.Instant

private const val PREFS_NAME = "tabs_device_restore"
private const val KEY_RESTORE_ID = "restore_id"
private const val KEY_BACKED_UP_AT = "backed_up_at"

class PreferencesDeviceRestoreRecord(
  context: Context,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : DeviceRestoreRecord {
  private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val _latest = MutableStateFlow(preferences.readRestore())

  override val latest: StateFlow<DeviceRestore?> = _latest.asStateFlow()

  override suspend fun save(restore: DeviceRestore) {
    commit {
      putInt(KEY_RESTORE_ID, restore.restoreId)
      putLong(KEY_BACKED_UP_AT, restore.backedUpAt.toEpochMilliseconds())
    }
    _latest.value = restore
  }

  override suspend fun clear() {
    _latest.value = null
    commit { clear() }
  }

  private suspend fun commit(change: SharedPreferences.Editor.() -> Unit) = withContext(dispatcher) {
    check(preferences.editAndCommit(change)) { "The device restore's record could not be kept" }
  }
}

private fun SharedPreferences.readRestore(): DeviceRestore? {
  if (!contains(KEY_BACKED_UP_AT)) return null
  return DeviceRestore(
    restoreId = getInt(KEY_RESTORE_ID, 0),
    backedUpAt = Instant.fromEpochMilliseconds(getLong(KEY_BACKED_UP_AT, 0)),
  )
}
