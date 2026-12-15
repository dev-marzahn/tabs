import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AppVersionTest {
  @Test
  fun parsesSemverIntoVersionCode() {
    val version = AppVersion.parse("1.2.3")
    assertEquals("1.2.3", version.name)
    assertEquals(10203, version.code)
  }

  @Test
  fun rejectsInvalidFormat() {
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("1.2") }
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("1.100.0") }
  }
}
