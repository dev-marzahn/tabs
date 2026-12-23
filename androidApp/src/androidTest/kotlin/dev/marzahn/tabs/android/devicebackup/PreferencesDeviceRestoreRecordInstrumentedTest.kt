package dev.marzahn.tabs.android.devicebackup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.logic.backup.DeviceRestore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class PreferencesDeviceRestoreRecordInstrumentedTest {
  @Test
  fun aDeviceRestoreIsKnownAtTheNextStartUntilItIsCleared() = runBlocking {
    val restore = DeviceRestore(restoreId = 7, backedUpAt = Instant.parse("2026-12-14T12:00:00.123Z"))

    recordAtAStart().save(restore)
    assertEquals(restore, recordAtAStart().latest.value)

    recordAtAStart().clear()
    assertNull(recordAtAStart().latest.value)
  }

  private fun recordAtAStart() =
    PreferencesDeviceRestoreRecord(ApplicationProvider.getApplicationContext<Context>())
}
