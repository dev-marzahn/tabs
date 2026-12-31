package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.ui.navigation.AddMedication
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.HeldBackToday
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

internal fun TabsNavigator.closeAddMedication() = leave(AddMedication)

internal fun TabsNavigator.finishAddMedication() = leaveFor(AddMedication, Home)

internal fun TabsNavigator.finishEditMedication(route: EditMedication, notices: EditMedicationNoticeHolder) {
  if (leave(route) == HeldBackToday.Opened) notices.moveToToday()
}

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
    val notices = koinInject<EditMedicationNoticeHolder>()
    EditMedicationScreen(
      medicationId = route.medicationId,
      onClose = { navigator.leave(route) },
      onFinish = { navigator.finishEditMedication(route, notices) },
      onSetStock = { navigator.navigate(StockCount(route.medicationId, replacesCount = false)) },
      onShowStock = { navigator.navigate(Stock(route.medicationId)) },
    )
  }
}
