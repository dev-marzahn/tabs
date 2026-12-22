package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.stock_new_count
import dev.marzahn.tabs.ui.resources.stock_set_title
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

internal fun TabsNavigator.showSavedCount(route: StockCount) {
  leave(route)
  popToOrOpen(Stock(route.medicationId))
}

@OptIn(KoinExperimentalAPI::class)
val stockUiModule = module {
  singleOf(::StockNoticeHolder)
  factoryOf(::MedicationStockReader)
  viewModelOf(::StockViewModel)
  viewModelOf(::StockCountViewModel)
  navigation<Stock> { route ->
    val navigator = koinInject<TabsNavigator>()
    StockScreen(
      viewModel = koinViewModel(key = "stock:${route.medicationId}") { parametersOf(route.medicationId) },
      onBack = { navigator.leave(route) },
      onEnterNewCount = { navigator.navigate(StockCount(route.medicationId, replacesCount = true)) },
      onShowMedication = { navigator.popToOrOpen(EditMedication(route.medicationId)) },
      onShowMedications = { navigator.popToOrOpen(Medications) },
    )
  }
  navigation<StockCount> { route ->
    val navigator = koinInject<TabsNavigator>()
    StockCountScreen(
      title = if (route.replacesCount) Res.string.stock_new_count else Res.string.stock_set_title,
      viewModel = koinViewModel(key = "stock-count:${route.medicationId}") { parametersOf(route.medicationId) },
      onClose = { navigator.leave(route) },
      onShowStock = { navigator.showSavedCount(route) },
      onShowMedications = { navigator.popToOrOpen(Medications) },
    )
  }
}
