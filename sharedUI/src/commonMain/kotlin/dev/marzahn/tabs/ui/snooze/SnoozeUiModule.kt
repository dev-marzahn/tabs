package dev.marzahn.tabs.ui.snooze

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val snoozeUiModule = module {
  singleOf(::SnoozeAvailability)
  singleOf(::InAppSnooze)
  singleOf(::SnoozeNotices)
}
