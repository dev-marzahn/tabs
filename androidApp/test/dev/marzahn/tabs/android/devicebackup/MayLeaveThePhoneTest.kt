package dev.marzahn.tabs.android.devicebackup

import android.app.backup.BackupAgent
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MayLeaveThePhoneTest {
  @Test
  fun recordsLeaveOnlyEndToEndEncryptedOrStraightToTheNewPhone() {
    assertTrue(mayLeaveThePhone(BackupAgent.FLAG_CLIENT_SIDE_ENCRYPTION_ENABLED))
    assertTrue(mayLeaveThePhone(BackupAgent.FLAG_DEVICE_TO_DEVICE_TRANSFER))
    assertFalse(mayLeaveThePhone(transportFlags = 0))
  }
}
