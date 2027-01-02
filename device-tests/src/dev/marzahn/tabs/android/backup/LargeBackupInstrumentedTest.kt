package dev.marzahn.tabs.android.backup

import android.content.Context
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.backup.BackupOpenResult
import dev.marzahn.tabs.logic.database.TabsDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File

@RunWith(AndroidJUnit4::class)
class LargeBackupInstrumentedTest {
  @Test
  fun aFileLargerThanTheAppsMemoryIsSavedAndOpened() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val backups = GlobalContext.get().get<BackupFiles>()
    GlobalContext.get().get<TabsDatabase>().fillWithIntakes()
    val file = File(context.cacheDir, "large.tabsbackup")

    backups.create(PASSWORD) { file.outputStream() }
    assertTrue(file.length() >= MINIMUM_FILE_BYTES)

    val opened = backups.open({ file.inputStream() }, PASSWORD) as BackupOpenResult.Opened
    assertEquals(1, opened.backup.medicationCount)
    opened.backup.close()
  }

  private suspend fun TabsDatabase.fillWithIntakes() = useWriterConnection { connection ->
    connection.usePrepared(
      "INSERT INTO medications (id, name, form, unit) VALUES (1, 'Examplin', 'Tablet', 'tablet')",
    ) { it.step() }
    connection.usePrepared(
      """
      WITH RECURSIVE numbers(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM numbers WHERE n < $INTAKES)
      INSERT INTO intakes (medication_id, kind, recorded_at_epoch_millis, logged_at_epoch_millis, amount)
      SELECT 1, 'Taken', 1700000000000 + n, 1700000000000 + n, '1' FROM numbers
      """.trimIndent(),
    ) { it.step() }
  }

  private companion object {
    const val PASSWORD = "correct horse"
    const val INTAKES = 3_000_000
    const val MINIMUM_FILE_BYTES = 200L * 1024 * 1024
  }
}
