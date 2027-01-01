package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.ui.backup.RestoredBackupNotices
import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.AddRefill
import dev.marzahn.tabs.ui.navigation.EditIntake
import dev.marzahn.tabs.ui.navigation.History
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.LogIntake
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.Settings
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val homeUiModule = module {
  factory {
    HomeScheduleLoader(
      medicationRepository = get(),
      scheduleRepository = get(),
      intakeRepository = get(),
      unscheduledIntakeRepository = get(),
      doses = get(),
      lowStocks = get(),
    )
  }
  viewModel {
    HomeViewModel(
      scheduleLoader = get(),
      intakeRepository = get(),
      clock = get(),
      timeZoneProvider = get(),
      reminderPermissions = get(),
      reminderScheduler = get(),
      deviceRestoreNotice = get(),
      doseSheetSnooze = get(),
      restoreFileChooser = get(),
    )
  }
  factoryOf(::DoseSheetSnooze)
  singleOf(::RestoredReminders) bind RestoredBackupNotices::class
  navigation<Home> {
    val navigator = koinInject<TabsNavigator>()
    HomeScreen(
      onAddMedication = { navigator.navigate(AddMedication) },
      topBarNavigation = TodayTopBarNavigation(
        onOpenHistory = { navigator.navigate(History) },
        onOpenMedications = { navigator.navigate(Medications) },
        onOpenSettings = { navigator.navigate(Settings) },
      ),
      listNavigation = TodayListNavigation(
        onLogIntake = { medicationId -> navigator.navigate(LogIntake(medicationId)) },
        onEditIntake = { intakeId -> navigator.navigate(EditIntake(intakeId)) },
        onAddRefill = { medicationId -> navigator.navigate(AddRefill(medicationId, openedFromToday = true)) },
      ),
    )
  }
}
