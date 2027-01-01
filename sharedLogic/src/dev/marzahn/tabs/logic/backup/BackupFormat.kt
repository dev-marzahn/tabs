package dev.marzahn.tabs.logic.backup

import dev.marzahn.tabs.logic.database.TABS_DATABASE_VERSION
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.SequenceInputStream
import java.nio.ByteBuffer
import java.security.DigestOutputStream
import java.security.GeneralSecurityException
import java.security.MessageDigest
import javax.crypto.Cipher
import kotlin.time.Instant

private const val FORMAT_VERSION = 1
private const val MAX_ITERATIONS = 10_000_000
private const val CHUNK_BYTES = 64 * 1024
private const val CHECKSUM_BYTES = 32
private const val SAVED_AT_BYTES = Long.SIZE_BYTES
private val mark = "TABSBKUP".encodeToByteArray()
private val headerBytesWithoutSalt = mark.size + 3 * Int.SIZE_BYTES

internal class BackupContents(val savedAt: Instant, val databaseVersion: Int)

private class BackupHeader(val databaseVersion: Int, val keyDerivation: KeyDerivation?) {
  val bytes: ByteArray = ByteBuffer.allocate(headerBytesWithoutSalt + (keyDerivation?.salt?.size ?: 0))
    .put(mark)
    .putInt(FORMAT_VERSION)
    .putInt(databaseVersion)
    .putInt(keyDerivation?.iterations ?: 0)
    .put(keyDerivation?.salt ?: byteArrayOf())
    .array()

  val tagBytes: Int = if (keyDerivation == null) 0 else TAG_BYTES

  fun chunkTransform(mode: Int, password: String?): ChunkTransform =
    when {
      keyDerivation == null -> { chunk, length, _ -> chunk.copyOf(length) }
      password == null -> refuse(BackupRefusal.NeedsPassword)
      else -> ChunkCipher(mode, keyDerivation.deriveKey(password), bytes)::processNext
    }
}

private typealias ChunkTransform = (chunk: ByteArray, length: Int, isLast: Boolean) -> ByteArray

internal suspend fun writeBackup(to: OutputStream, database: File, savedAt: Instant, password: String?) {
  val header = BackupHeader(TABS_DATABASE_VERSION, password?.let { KeyDerivation.withNewSalt() })
  val encrypt = header.chunkTransform(Cipher.ENCRYPT_MODE, password)
  val savedAtBytes = ByteBuffer.allocate(SAVED_AT_BYTES).putLong(savedAt.toEpochMilliseconds()).array()
  val checksummed = DigestOutputStream(to, sha256())
  checksummed.write(header.bytes)
  SequenceInputStream(ByteArrayInputStream(savedAtBytes), database.inputStream()).use { contents ->
    contents.forEachChunk(SAVED_AT_BYTES + database.length(), CHUNK_BYTES) { chunk, length, isLast ->
      checksummed.write(encrypt(chunk, length, isLast))
    }
  }
  to.write(checksummed.messageDigest.digest())
}

internal suspend fun copyPickedFile(from: InputStream, to: File) {
  if (!from.startsWithMark()) refuse(BackupRefusal.NotATabsBackup)
  to.outputStream().use { copy ->
    copy.write(mark)
    val buffer = ByteArray(CHUNK_BYTES)
    var length = from.read(buffer)
    while (length >= 0) {
      currentCoroutineContext().ensureActive()
      copy.write(buffer, 0, length)
      length = from.read(buffer)
    }
  }
}

internal suspend fun readBackup(backup: File, password: String?, database: File): BackupContents {
  if (!backup.hasValidChecksum()) refuse(BackupRefusal.Damaged)
  return backup.inputStream().use { input ->
    val header = DataInputStream(input).readHeader()
    val contentsBytes = backup.length() - header.bytes.size - CHECKSUM_BYTES
    if (contentsBytes < SAVED_AT_BYTES + header.tagBytes) refuse(BackupRefusal.Damaged)
    val decrypt = header.chunkTransform(Cipher.DECRYPT_MODE, password)
    val savedAt = input.readContents(contentsBytes, CHUNK_BYTES + header.tagBytes, decrypt, database)
    BackupContents(savedAt, header.databaseVersion)
  }
}

private suspend fun InputStream.readContents(
  contentsBytes: Long,
  chunkBytes: Int,
  decrypt: ChunkTransform,
  database: File,
): Instant {
  val savedAtBytes = ByteBuffer.allocate(SAVED_AT_BYTES)
  database.outputStream().use { copy ->
    forEachChunk(contentsBytes, chunkBytes) { chunk, length, isLast ->
      val contents = try {
        decrypt(chunk, length, isLast)
      } catch (_: GeneralSecurityException) {
        refuse(BackupRefusal.WrongPassword)
      }
      val savedAtLength = minOf(savedAtBytes.remaining(), contents.size)
      savedAtBytes.put(contents, 0, savedAtLength)
      copy.write(contents, savedAtLength, contents.size - savedAtLength)
    }
  }
  return Instant.fromEpochMilliseconds(savedAtBytes.getLong(0))
}

private fun InputStream.startsWithMark(): Boolean =
  try {
    readExactly(mark.size).contentEquals(mark)
  } catch (_: EOFException) {
    false
  }

private suspend fun File.hasValidChecksum(): Boolean {
  val checksummedBytes = length() - CHECKSUM_BYTES
  if (checksummedBytes < headerBytesWithoutSalt) return false
  return inputStream().use { input ->
    val digest = sha256()
    input.forEachChunk(checksummedBytes, CHUNK_BYTES) { chunk, length, _ -> digest.update(chunk, 0, length) }
    input.readExactly(CHECKSUM_BYTES).contentEquals(digest.digest())
  }
}

private fun DataInputStream.readHeader(): BackupHeader {
  readExactly(mark.size)
  val formatVersion = readInt()
  val databaseVersion = readInt()
  val iterations = readInt()
  if (formatVersion > FORMAT_VERSION || databaseVersion > TABS_DATABASE_VERSION || iterations > MAX_ITERATIONS) {
    refuse(BackupRefusal.FromNewerTabs)
  }
  if (formatVersion < 1 || databaseVersion < 1 || iterations < 0) refuse(BackupRefusal.Damaged)
  return BackupHeader(
    databaseVersion = databaseVersion,
    keyDerivation = if (iterations == 0) null else KeyDerivation(iterations, readExactly(SALT_BYTES)),
  )
}

private suspend fun InputStream.forEachChunk(
  totalBytes: Long,
  chunkBytes: Int,
  action: (chunk: ByteArray, length: Int, isLast: Boolean) -> Unit,
) {
  val input = DataInputStream(this)
  val chunk = ByteArray(chunkBytes)
  var remaining = totalBytes
  while (remaining > 0) {
    currentCoroutineContext().ensureActive()
    val length = minOf(remaining, chunkBytes.toLong()).toInt()
    input.readFully(chunk, 0, length)
    remaining -= length
    action(chunk, length, remaining == 0L)
  }
}

private fun InputStream.readExactly(count: Int): ByteArray =
  ByteArray(count).also(DataInputStream(this)::readFully)

private fun sha256(): MessageDigest = MessageDigest.getInstance("SHA-256")
