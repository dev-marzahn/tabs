package dev.marzahn.tabs.android.di

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.test.verify.verify
import kotlin.test.Test

class AndroidAppModuleTest {
  @OptIn(KoinExperimentalAPI::class)
  @Test
  fun koinModuleGraphIsValid() {
    androidAppModule.verify(
      extraTypes = listOf(
        Context::class,
        Application::class,
        SavedStateHandle::class,
      ),
    )
  }
}
