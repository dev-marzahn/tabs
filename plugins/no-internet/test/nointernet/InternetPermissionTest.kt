package nointernet

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InternetPermissionTest {
  @Test
  fun allowsOtherPermissions() {
    val manifest = manifestWith("""<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />""")

    assertFalse(declaresInternetPermission(manifest))
  }

  @Test
  fun findsTheInternetPermission() {
    val manifest = manifestWith("""<uses-permission android:name="android.permission.INTERNET" />""")

    assertTrue(declaresInternetPermission(manifest))
  }

  @Test
  fun findsTheInternetPermissionForAndroid6AndLater() {
    val manifest = manifestWith("""<uses-permission-sdk-23 android:name="android.permission.INTERNET" />""")

    assertTrue(declaresInternetPermission(manifest))
  }

  private fun manifestWith(permission: String) = """
    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.marzahn.tabs">
      $permission
      <application android:label="Tabs" />
    </manifest>
  """.trimIndent()
}
