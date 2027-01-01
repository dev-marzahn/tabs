package dev.marzahn.tabs.ui.about

import androidx.compose.ui.platform.UriHandler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CatalogueLicenceTest {
  @Test
  fun availableBrowserOpensTheOpenGovernmentLicence() {
    val browser = object : UriHandler {
      var openedUri: String? = null

      override fun openUri(uri: String) {
        openedUri = uri
      }
    }

    assertTrue(browser.tryOpenLicence())
    assertEquals("https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/", browser.openedUri)
  }

  @Test
  fun missingBrowserLeavesTheLicenceUnavailable() {
    val browser = object : UriHandler {
      override fun openUri(uri: String): Unit = throw IllegalArgumentException("No browser installed")
    }

    assertFalse(browser.tryOpenLicence())
  }

  @Test
  fun deniedBrowserLaunchLeavesTheLicenceUnavailable() {
    val browser = object : UriHandler {
      override fun openUri(uri: String): Unit = throw SecurityException()
    }

    assertFalse(browser.tryOpenLicence())
  }
}
