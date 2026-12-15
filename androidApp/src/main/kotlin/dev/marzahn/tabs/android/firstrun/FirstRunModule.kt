package dev.marzahn.tabs.android.firstrun

import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val firstRunModule = module {
  single<FirstRunStorage> { AndroidFirstRunStorage(androidContext()) }
}
