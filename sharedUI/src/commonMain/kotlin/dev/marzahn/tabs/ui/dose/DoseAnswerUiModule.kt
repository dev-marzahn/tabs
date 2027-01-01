package dev.marzahn.tabs.ui.dose

import dev.marzahn.tabs.ui.navigation.DoseAnswer
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import kotlinx.datetime.LocalDateTime
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation

internal fun TabsNavigator.closeDoses(doses: DoseAnswer) {
  if (currentRoute == doses) replaceAll(Home)
}

@OptIn(KoinExperimentalAPI::class)
val doseAnswerUiModule = module {
  factoryOf(::DoseAnswerSnooze)
  singleOf(::FailedAnswers)
  viewModel { (dueAt: LocalDateTime) ->
    DoseAnswerViewModel(
      dueAt = dueAt,
      doses = get(),
      snooze = get(),
      screenWrites = get(),
      failedAnswers = get(),
      intakeRepository = get(),
      clock = get(),
      timeZoneProvider = get(),
    )
  }
  navigation<DoseAnswer> { route ->
    val navigator = koinInject<TabsNavigator>()
    DoseAnswerScreen(
      dueAt = route.dueAt,
      onNavigateToToday = { navigator.closeDoses(route) },
      interceptsSystemBack = !navigator.isTodayNextBehind,
    )
  }
}
