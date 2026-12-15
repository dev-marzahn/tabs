package dev.marzahn.tabs.ui.di

import dev.marzahn.tabs.ui.addmedication.addMedicationUiModule
import dev.marzahn.tabs.ui.dose.doseAnswerUiModule
import dev.marzahn.tabs.ui.firstrun.firstRunUiModule
import dev.marzahn.tabs.ui.home.homeUiModule
import org.koin.dsl.module

val uiModule = module {
  includes(
    homeUiModule,
    addMedicationUiModule,
    doseAnswerUiModule,
    firstRunUiModule,
  )
}
