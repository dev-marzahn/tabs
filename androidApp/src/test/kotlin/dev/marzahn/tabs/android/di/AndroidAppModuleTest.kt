package dev.marzahn.tabs.android.di

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.android.lock.frontWatchModule
import dev.marzahn.tabs.ui.dose.DoseAnswerViewModel
import dev.marzahn.tabs.ui.intake.IntakeFormViewModel
import dev.marzahn.tabs.ui.intake.IntakeTarget
import kotlinx.datetime.LocalDateTime
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.definition
import org.koin.test.verify.injectedParameters
import org.koin.test.verify.verify
import kotlin.test.Test

class AndroidAppModuleTest {
  @OptIn(KoinExperimentalAPI::class)
  @Test
  fun koinModuleGraphIsValid() {
    module { includes(androidAppModule, frontWatchModule()) }.verify(
      extraTypes = listOf(
        Context::class,
        Application::class,
        SavedStateHandle::class,
      ),
      injections = injectedParameters(
        definition<DoseAnswerViewModel>(LocalDateTime::class),
        definition<IntakeFormViewModel>(IntakeTarget::class),
      ),
    )
  }
}
