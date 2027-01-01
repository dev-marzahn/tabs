package dev.marzahn.tabs.ui.intake

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.navigation.EditIntake
import dev.marzahn.tabs.ui.navigation.LogIntake
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.TabsRoute
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

@OptIn(KoinExperimentalAPI::class)
val intakeUiModule = module {
  singleOf(::IntakeNoticeHolder)
  viewModel { params ->
    IntakeFormViewModel(
      target = params.get(),
      medicationRepository = get(),
      unscheduledIntakeRepository = get(),
      noticeHolder = get(),
      clock = get(),
      timeZoneProvider = get(),
    )
  }
  navigation<LogIntake> { route ->
    IntakeFormEntry(route, IntakeTarget.Log(route.medicationId), viewModelKey = "log-intake")
  }
  navigation<EditIntake> { route ->
    IntakeFormEntry(route, IntakeTarget.Edit(route.intakeId), viewModelKey = "edit-intake:${route.intakeId}")
  }
}

@Composable
private fun IntakeFormEntry(route: TabsRoute, target: IntakeTarget, viewModelKey: String) {
  val navigator = koinInject<TabsNavigator>()
  IntakeFormScreen(
    viewModel = koinViewModel(key = viewModelKey) { parametersOf(target) },
    onClose = { navigator.leave(route) },
  )
}
