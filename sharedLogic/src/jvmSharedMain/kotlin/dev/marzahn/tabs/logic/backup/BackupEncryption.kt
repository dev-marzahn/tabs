package dev.marzahn.tabs.logic.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal const val TAG_BYTES = 16
internal const val SALT_BYTES = 16
private const val ITERATIONS = 600_000
private const val KEY_BITS = 256
private const val NONCE_BYTES = 12
private const val NONCE_NUMBER_AT = 3
private const val NONCE_LAST_FLAG_AT = 11

internal class KeyDerivation(val iterations: Int, val salt: ByteArray) {
  fun deriveKey(password: String): SecretKey {
    val characters = Normalizer.normalize(password, Normalizer.Form.NFC).toCharArray()
    val spec = PBEKeySpec(characters, salt, iterations, KEY_BITS)
    val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec)
    return SecretKeySpec(key.encoded, "AES")
  }

  companion object {
    fun withNewSalt() = KeyDerivation(ITERATIONS, ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes))
  }
}

internal class ChunkCipher(private val mode: Int, private val key: SecretKey, private val header: ByteArray) {
  private val cipher = Cipher.getInstance("AES/GCM/NoPadding")
  private var chunkNumber = 0L

  fun processNext(chunk: ByteArray, length: Int, isLast: Boolean): ByteArray {
    val nonce = ByteBuffer.allocate(NONCE_BYTES)
      .putLong(NONCE_NUMBER_AT, chunkNumber++)
      .put(NONCE_LAST_FLAG_AT, if (isLast) 1 else 0)
      .array()
    cipher.init(mode, key, GCMParameterSpec(TAG_BYTES * Byte.SIZE_BITS, nonce))
    cipher.updateAAD(header)
    return cipher.doFinal(chunk, 0, length)
  }
}
