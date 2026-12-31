package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.navigation.TabsNavigator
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
    val viewModel = koinViewModel<StockCountViewModel>(key = "stock-count:${route.medicationId}") {
      parametersOf(route.medicationId)
    }
    StockFormScreen(
      texts = if (route.replacesCount) StockFormTexts.NewCount else StockFormTexts.FirstCount,
      viewModel = viewModel,
      onExit = { exit ->
        when (exit) {
          StockFormExit.Closed -> navigator.leave(route)
          StockFormExit.Saved -> navigator.showSavedCount(route)
          StockFormExit.MedicationGone -> navigator.popToOrOpen(Medications)
        }
      },
    ) { form, errorFocus -> StockCountFields(form, errorFocus, viewModel::onTypedChange) }
  }
}
