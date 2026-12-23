package dev.marzahn.tabs.logic.backup

import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.lastRestoreId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.time.Instant

interface DeviceRestoreNotice {
  val backedUpAt: Flow<Instant?>

  suspend fun close()
}

data class DeviceRestore(val restoreId: Int, val backedUpAt: Instant)

interface DeviceRestoreRecord {
  val latest: StateFlow<DeviceRestore?>

  suspend fun save(restore: DeviceRestore)

  suspend fun clear()
}

class RecordedDeviceRestoreNotice(
  private val record: DeviceRestoreRecord,
  database: TabsDatabase,
) : DeviceRestoreNotice {
  override val backedUpAt: Flow<Instant?> =
    combine(record.latest, database.invalidationTracker.createFlow("medications")) { restore, _ ->
      restore?.takeIf { it.restoreId == database.lastRestoreId() }?.backedUpAt
    }.distinctUntilChanged()

  override suspend fun close() = record.clear()
}
