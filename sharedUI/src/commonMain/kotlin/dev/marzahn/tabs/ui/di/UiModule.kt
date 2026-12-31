package dev.marzahn.tabs.ui.di

import dev.marzahn.tabs.ui.about.aboutUiModule
import dev.marzahn.tabs.ui.addmedication.addMedicationUiModule
import dev.marzahn.tabs.ui.backup.backupUiModule
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.dose.doseAnswerUiModule
import dev.marzahn.tabs.ui.firstrun.firstRunUiModule
import dev.marzahn.tabs.ui.history.historyUiModule
import dev.marzahn.tabs.ui.home.homeUiModule
import dev.marzahn.tabs.ui.intake.intakeUiModule
import dev.marzahn.tabs.ui.lock.lockUiModule
import dev.marzahn.tabs.ui.medications.medicationsUiModule
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.settings.settingsUiModule
import dev.marzahn.tabs.ui.snooze.snoozeUiModule
import dev.marzahn.tabs.ui.stock.stockUiModule
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val uiModule = module {
  singleOf(::TabsNavigator)
  singleOf(::ScreenTitleFocus)
  includes(
    aboutUiModule,
    addMedicationUiModule,
    backupUiModule,
    doseAnswerUiModule,
    firstRunUiModule,
    historyUiModule,
    homeUiModule,
    intakeUiModule,
    lockUiModule,
    medicationsUiModule,
    settingsUiModule,
    snoozeUiModule,
    stockUiModule,
  )
}
