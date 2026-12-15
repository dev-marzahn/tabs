package dev.marzahn.tabs.android.di

import dev.marzahn.tabs.ui.di.uiModule
import org.koin.dsl.module

val androidAppModule = module {
  includes(uiModule)
}
