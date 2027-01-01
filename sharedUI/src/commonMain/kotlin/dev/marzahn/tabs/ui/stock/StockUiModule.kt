package dev.marzahn.tabs.ui.stock

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.navigation.AddRefill
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.HeldBackToday
import dev.marzahn.tabs.ui.navigation.LowStockWarning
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
import org.koin.core.parameter.ParametersHolder
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

internal fun TabsNavigator.exitForm(route: TabsRoute, exit: StockFormExit) = when (exit) {
  StockFormExit.Closed -> leave(route)
  is StockFormExit.To -> leaveFor(route, exit.screen)
}

internal fun TabsNavigator.exitFormWithNotice(route: TabsRoute, exit: StockFormExit, notices: StockNoticeHolder) {
  if (exitForm(route, exit) == HeldBackToday.Opened) notices.moveToToday()
}

internal fun TabsNavigator.stockNavigation(route: Stock) = StockNavigation(
  onBack = { leave(route) },
  onEnterNewCount = { navigate(StockCount(route.medicationId, replacesCount = true)) },
  onAddRefill = { navigate(AddRefill(route.medicationId)) },
  onChangeWarning = { navigate(LowStockWarning(route.medicationId)) },
  onShowMedication = { leaveFor(route, EditMedication(route.medicationId)) },
  onShowMedications = { leaveFor(route, Medications) },
)

@OptIn(KoinExperimentalAPI::class)
val stockUiModule = module {
  singleOf(::StockNoticeHolder)
  factoryOf(::MedicationStockReader)
  factoryOf(::StockFormStore)
  factory { PackSizeFinder(inject()) }
  viewModelOf(::StockViewModel)
  viewModelOf(::StockCountViewModel)
  viewModelOf(::AddRefillViewModel)
  viewModelOf(::LowStockWarningViewModel)
  navigation<Stock> { route ->
    val navigator = koinInject<TabsNavigator>()
    StockScreen(
      route = route,
      viewModel = koinViewModel(key = "stock:${route.medicationId}") { parametersOf(route.medicationId) },
      navigation = navigator.stockNavigation(route),
    )
  }
  navigation<StockCount> { route ->
    val texts = if (route.replacesCount) StockFormTexts.NewCount else StockFormTexts.FirstCount
    StockFormRoute<StockCountContent, StockCountViewModel>(
      route,
      parametersOf(route.medicationId),
      texts,
      TabsTheme.spacing.extraLarge,
    ) { viewModel, form, errorFocus ->
      StockCountFields(form, errorFocus[StockFormField.Quantity], viewModel::onTypedChange)
    }
  }
  navigation<AddRefill> { route ->
    StockFormRoute<AddRefillContent, AddRefillViewModel>(
      route,
      parametersOf(route),
      StockFormTexts.Refill,
      TabsTheme.spacing.section,
    ) { viewModel, form, errorFocus ->
      AddRefillFields(form, errorFocus[StockFormField.Quantity], viewModel::onChoose, viewModel::onTypedChange)
    }
  }
  navigation<LowStockWarning> { route ->
    StockFormRoute<LowStockWarningContent, LowStockWarningViewModel>(
      route,
      parametersOf(route),
      StockFormTexts.LowStockWarning,
      TabsTheme.spacing.extraLarge,
    ) { viewModel, form, errorFocus ->
      LowStockWarningFields(form, errorFocus, viewModel::onDaysChange, viewModel::onTypedChange)
    }
  }
}

@Composable
private inline fun <Content : StockFormContent, reified Model : StockFormViewModel<Content>> StockFormRoute(
  route: TabsRoute,
  parameters: ParametersHolder,
  texts: StockFormTexts,
  sectionSpacing: Dp,
  crossinline fields: @Composable ColumnScope.(Model, StockFormUiState.Form<Content>, StockFormFocus) -> Unit,
) {
  val navigator = koinInject<TabsNavigator>()
  val notices = koinInject<StockNoticeHolder>()
  val viewModel = koinViewModel<Model>(key = "$route") { parameters }
  StockFormScreen(
    texts,
    viewModel,
    sectionSpacing,
    onExit = { navigator.exitFormWithNotice(route, it, notices) },
  ) { form, errorFocus ->
    fields(viewModel, form, errorFocus)
  }
}
