import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ReleaseKeyTest {
  private val complete = mapOf(
    "ANDROID_KEYSTORE_FILE" to "/keys/tabs.jks",
    "ANDROID_KEYSTORE_PASSWORD" to "store",
    "ANDROID_KEY_ALIAS" to "tabs",
    "ANDROID_KEY_PASSWORD" to "key",
  )

  @Test
  fun readsEachVariableIntoItsOwnField() {
    val key = ReleaseKey.fromEnvironment(complete::get)

    assertEquals(ReleaseKey(java.io.File("/keys/tabs.jks"), "store", "tabs", "key"), key)
  }

  @Test
  fun aBuildWithNoKeyIsUnsigned() {
    assertNull(ReleaseKey.fromEnvironment { null })
  }

  @Test
  fun toStringRedactsPasswords() {
    val key = ReleaseKey(java.io.File("/keys/tabs.jks"), "s3cr3t-store", "tabs", "s3cr3t-key")
    val rendered = key.toString()

    assertFalse(rendered.contains("s3cr3t-store"))
    assertFalse(rendered.contains("s3cr3t-key"))
  }

  @Test
  fun aKeyMissingAVariableFailsTheBuildNamingIt() {
    val error = assertFailsWith<IllegalArgumentException> {
      ReleaseKey.fromEnvironment((complete + ("ANDROID_KEY_PASSWORD" to ""))::get)
    }

    assertEquals(
      "Release signing needs all of ANDROID_KEYSTORE_FILE, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, " +
        "ANDROID_KEY_PASSWORD; missing ANDROID_KEY_PASSWORD",
      error.message,
    )
  }
}
