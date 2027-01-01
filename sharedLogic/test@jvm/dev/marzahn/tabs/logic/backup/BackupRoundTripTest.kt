package dev.marzahn.tabs.logic.backup

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupRoundTripTest {
  @Test
  fun anOpenedFileHoldsEveryRecordAndSaysWhenItWasSaved() = withBackupHarness {
    recordUnscheduledIntakes(count = 1_200)
    val live = database.records()

    for (password in listOf(null, PASSWORD)) {
      val opened = open(save(password), password).opened()

      assertEquals(live, openedRecords(opened))
      assertEquals(savedAt, opened.savedAt)
      assertEquals(3, opened.medicationCount)
      opened.close()
      assertEquals(emptyList(), stagedFiles)
    }
    assertEquals(live, database.records())
  }

  @Test
  fun aPasswordHidesEveryRecordAndMakesEachFileDifferent() = withBackupHarness {
    val entered = listOf("Examplin", "50 mg", "Placebrin", "Samplex", "1.25")
    val plain = save().decodeToString()
    entered.forEach { assertContains(plain, it) }

    val first = save(PASSWORD)
    val second = save(PASSWORD)

    entered.forEach { assertFalse(it in first.decodeToString()) }
    val afterHeader = PASSWORD_HEADER_BYTES until first.size
    assertFalse(first.sliceArray(afterHeader).contentEquals(second.sliceArray(afterHeader)))
  }

  @Test
  fun thePasswordOpensTheFileHoweverTheKeyboardComposesIt() = withBackupHarness {
    val file = save("p\u00e4ssword")

    open(file, "pa\u0308ssword").opened().close()
  }

  @Test
  fun aSaveThatFailsSaysSoAndLeavesNoCopy() = withBackupHarness {
    val failingSinks = listOf(
      BackupSink { throw IOException("Examplin.tabsbackup") },
      BackupSink { FailingOutputStream(failsOnClose = false) },
      BackupSink { FailingOutputStream(failsOnClose = true) },
    )

    for (sink in failingSinks) {
      val failure = assertFailsWith<BackupNotSavedException> { backups.create(PASSWORD, sink) }

      assertFalse("Examplin" in failure.stackTraceToString())
      assertNull(failure.cause)
      assertEquals(emptyList(), stagedFiles)
    }
  }

  @Test
  fun aCancelledOpenLeavesNoCopy() = withBackupHarness {
    val file = save()
    runBlocking {
      lateinit var opening: Job
      opening = launch {
        backups.open({ CancellingInputStream(file) { opening.cancel() } }, password = null)
      }
      opening.join()

      assertTrue(opening.isCancelled)
    }
    assertEquals(emptyList(), stagedFiles)
  }

  @Test
  fun startingAgainDeletesCopiesLeftBehind() = withBackupHarness {
    open(save()).opened()
    assertEquals(1, stagedFiles.size)

    staging.deleteLeftovers()

    assertEquals(emptyList(), stagedFiles)
  }

  private class FailingOutputStream(private val failsOnClose: Boolean) : OutputStream() {
    private val written = ByteArrayOutputStream()

    override fun write(byte: Int) {
      if (!failsOnClose) throw IOException("Examplin.tabsbackup")
      written.write(byte)
    }

    override fun close() {
      if (failsOnClose) throw IOException("Examplin.tabsbackup")
    }
  }

  private class CancellingInputStream(file: ByteArray, private val cancel: () -> Unit) : InputStream() {
    private val content = ByteArrayInputStream(file)

    override fun read(): Int = content.read()

    override fun read(into: ByteArray, offset: Int, length: Int): Int {
      cancel()
      return content.read(into, offset, length)
    }
  }

  private companion object {
    const val PASSWORD_HEADER_BYTES = 36
  }
}
