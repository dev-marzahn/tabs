package dev.marzahn.tabs.android.home

import dev.marzahn.tabs.logic.backup.DeviceRestoreNotice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Instant

internal class FakeDeviceRestoreNotice(backedUpAt: Instant? = null) : DeviceRestoreNotice {
  override val backedUpAt = MutableStateFlow(backedUpAt)

  override suspend fun close() {
    backedUpAt.value = null
  }
}
