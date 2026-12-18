package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

internal fun TabsNavigator.closeAddMedication() = pop()

internal fun TabsNavigator.finishAddMedication() = replaceAll(Home)

@OptIn(KoinExperimentalAPI::class)
val addMedicationUiModule = module {
  singleOf(::SavedMedicationNoticeHolder)
  singleOf(::EditMedicationNoticeHolder)
  viewModelOf(::AddMedicationViewModel)
  viewModelOf(::EditMedicationViewModel)
  navigation<AddMedication> {
    val navigator = koinInject<TabsNavigator>()
    AddMedicationScreen(
      onClose = navigator::closeAddMedication,
      onSaveComplete = navigator::finishAddMedication,
    )
  }
  navigation<EditMedication> { route ->
    val navigator = koinInject<TabsNavigator>()
    EditMedicationScreen(
      medicationId = route.medicationId,
      onClose = navigator::pop,
      onFinish = navigator::pop,
    )
  }
}
