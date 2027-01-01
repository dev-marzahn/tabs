package dev.marzahn.tabs.ui.lock

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val lockUiModule = module {
  viewModelOf(::LockViewModel)
}
