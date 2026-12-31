package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.navigation.AddRefill
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.Stock
import dev.marzahn.tabs.ui.navigation.StockCount
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

internal fun TabsNavigator.exitForm(route: TabsRoute, medicationId: Long, exit: StockFormExit) = when (exit) {
  StockFormExit.Closed -> leave(route)
  StockFormExit.Saved -> leaveFor(route, Stock(medicationId))
  StockFormExit.StockStopped -> leaveFor(route, EditMedication(medicationId))
  StockFormExit.MedicationGone -> leaveFor(route, Medications)
}

@OptIn(KoinExperimentalAPI::class)
val stockUiModule = module {
  singleOf(::StockNoticeHolder)
  factoryOf(::MedicationStockReader)
  factory { PackSizeFinder(inject()) }
  viewModelOf(::StockViewModel)
  viewModelOf(::StockCountViewModel)
  viewModelOf(::AddRefillViewModel)
  navigation<Stock> { route ->
    val navigator = koinInject<TabsNavigator>()
    StockScreen(
      route = route,
      viewModel = koinViewModel(key = "stock:${route.medicationId}") { parametersOf(route.medicationId) },
      onBack = { navigator.leave(route) },
      onEnterNewCount = { navigator.navigate(StockCount(route.medicationId, replacesCount = true)) },
      onAddRefill = { navigator.navigate(AddRefill(route.medicationId)) },
      onShowMedication = { navigator.popToOrOpen(EditMedication(route.medicationId)) },
      onShowMedications = { navigator.popToOrOpen(Medications) },
    )
  }
  navigation<StockCount> { route ->
    val texts = if (route.replacesCount) StockFormTexts.NewCount else StockFormTexts.FirstCount
    StockFormRoute<StockCountContent, StockCountViewModel>(
      route,
      route.medicationId,
      texts,
      TabsTheme.spacing.large,
    ) { viewModel, form, errorFocus -> StockCountFields(form, errorFocus, viewModel::onTypedChange) }
  }
  navigation<AddRefill> { route ->
    StockFormRoute<AddRefillContent, AddRefillViewModel>(
      route,
      route.medicationId,
      StockFormTexts.Refill,
      TabsTheme.spacing.extraLarge,
    ) { viewModel, form, errorFocus ->
      AddRefillFields(form, errorFocus, viewModel::onChoose, viewModel::onTypedChange)
    }
  }
}

@Composable
private inline fun <Content : StockFormContent, reified Model : StockFormViewModel<Content>> StockFormRoute(
  route: TabsRoute,
  medicationId: Long,
  texts: StockFormTexts,
  sectionSpacing: Dp,
  crossinline fields: @Composable ColumnScope.(Model, StockFormUiState.Form<Content>, FocusRequester) -> Unit,
) {
  val navigator = koinInject<TabsNavigator>()
  val viewModel = koinViewModel<Model>(key = "$route") { parametersOf(medicationId) }
  StockFormScreen(texts, viewModel, sectionSpacing, onExit = { navigator.exitForm(route, medicationId, it) }) {
      form, errorFocus ->
    fields(viewModel, form, errorFocus)
  }
}
