package dev.marzahn.tabs.ui.test

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import java.util.Locale

@OptIn(ExperimentalTestApi::class)
internal fun runComposeUiTestOnAPhoneSetTo(language: Locale, test: suspend ComposeUiTest.() -> Unit) {
  val originalLanguage = Locale.getDefault()
  Locale.setDefault(language)
  try {
    runComposeUiTest { test() }
  } finally {
    Locale.setDefault(originalLanguage)
  }
}
