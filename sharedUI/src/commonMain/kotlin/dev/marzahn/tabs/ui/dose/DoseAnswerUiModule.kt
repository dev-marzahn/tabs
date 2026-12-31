package dev.marzahn.tabs.ui.dose

import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlinx.datetime.LocalDateTime
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

internal fun TabsNavigator.closeDoses() = replaceAll(Home)

@OptIn(KoinExperimentalAPI::class)
val doseAnswerUiModule = module {
  viewModel { (dueAt: LocalDateTime) ->
    DoseAnswerViewModel(
      dueAt = dueAt,
      doses = get(),
      intakeRepository = get(),
      clock = get(),
      timeZoneProvider = get(),
    )
  }
  navigation<DoseAnswer> { route ->
    val navigator = koinInject<TabsNavigator>()
    DoseAnswerScreen(
      dueAt = route.dueAt,
      onNavigateToToday = navigator::closeDoses,
      interceptsSystemBack = !navigator.isTodayNextBehind,
    )
  }
}
