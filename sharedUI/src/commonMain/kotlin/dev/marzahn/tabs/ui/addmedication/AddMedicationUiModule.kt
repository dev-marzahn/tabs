package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val addMedicationUiModule = module {
  singleOf(::SavedMedicationNoticeHolder)
  viewModelOf(::AddMedicationViewModel)
  navigation<AddMedication> {
    val navigator = koinInject<TabsNavigator>()
    AddMedicationScreen(
      onClose = navigator::pop,
      onSaveComplete = navigator::pop,
    )
  }
  navigation<EditMedication> {
    EditMedicationPlaceholderScreen()
  }
}
