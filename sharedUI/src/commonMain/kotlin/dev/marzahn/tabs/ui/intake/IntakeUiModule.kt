package dev.marzahn.tabs.ui.intake

import dev.marzahn.tabs.ui.navigation.EditIntake
import dev.marzahn.tabs.ui.navigation.LogIntake
import dev.marzahn.tabs.ui.navigation.TabsNavigator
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
    val navigator = koinInject<TabsNavigator>()
    IntakeFormScreen(
      viewModel = koinViewModel(key = "log-intake") {
        parametersOf(IntakeTarget.Log(route.medicationId))
      },
      onClose = navigator::pop,
    )
  }
  navigation<EditIntake> { route ->
    val navigator = koinInject<TabsNavigator>()
    IntakeFormScreen(
      viewModel = koinViewModel(key = "edit-intake:${route.intakeId}") {
        parametersOf(IntakeTarget.Edit(route.intakeId))
      },
      onClose = navigator::pop,
    )
  }
}
