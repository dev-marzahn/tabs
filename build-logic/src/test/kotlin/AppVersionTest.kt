import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AppVersionTest {
  @Test
  fun aStableVersionIsItsOwnName() {
    assertEquals("1.2.3", AppVersion.parse("1.2.3").name)
  }

  @Test
  fun aPrereleaseVersionIsItsOwnName() {
    assertEquals("0.0.0+12.abc1234", AppVersion.parse("0.0.0+12.abc1234").name)
  }

  @Test
  fun aLaterCanaryInstallsOverAnEarlierOne() {
    assertTrue(AppVersion.parse("0.1.0+13.0123abc").code > AppVersion.parse("0.1.0+12.abc1234").code)
  }

  @Test
  fun aCanaryInstallsOverTheStableReleaseItFollows() {
    assertTrue(AppVersion.parse("0.1.0+1.abc1234").code > AppVersion.parse("0.1.0").code)
  }

  @Test
  fun zeroVersionProducesAPositiveVersionCode() {
    assertTrue(AppVersion.parse("0.0.0").code > 0)
    assertTrue(AppVersion.parse("0.0.0+0.abc1234").code > 0)
  }

  @Test
  fun handlesOverAThousandCommitsAfterAStableTag() {
    val thousand = AppVersion.parse("0.0.0+1000.abc1234").code
    val nineNineNine = AppVersion.parse("0.0.0+999.abc1234").code
    val nextPatch = AppVersion.parse("0.0.1").code

    assertTrue(thousand > nineNineNine)
    assertTrue(nextPatch > thousand)
  }

  @Test
  fun aStableReleaseInstallsOverEveryCanaryOfTheReleaseBefore() {
    val lastCanaryOfPatch = AppVersion.parse("0.1.9+9999.abc1234").code
    val lastCanaryOfMinor = AppVersion.parse("0.99.99+9999.abc1234").code
    assertTrue(AppVersion.parse("0.1.10").code > lastCanaryOfPatch)
    assertTrue(AppVersion.parse("1.0.0").code > lastCanaryOfMinor)
  }

  @Test
  fun rejectsWhatNoReleaseOrCanaryIsCalled() {
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("1.2") }
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("1.100.0") }
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("v1.2.3") }
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("1.2.3+12") }
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("1.2.3-rc1") }
  }

  @Test
  fun rejectsAVersionCodeAndroidCannotHold() {
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("0.1.0+10000.abc1234") }
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("21.0.0") }
    assertFailsWith<IllegalArgumentException> { AppVersion.parse("2305843009213693952.0.1") }
  }
}
