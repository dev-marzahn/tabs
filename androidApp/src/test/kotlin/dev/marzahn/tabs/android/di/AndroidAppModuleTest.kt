package dev.marzahn.tabs.android.di

import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.test.verify.verify
import kotlin.test.Test

class AndroidAppModuleTest {
  @OptIn(KoinExperimentalAPI::class)
  @Test
  fun koinModuleGraphIsValid() {
    androidAppModule.verify()
  }
}
