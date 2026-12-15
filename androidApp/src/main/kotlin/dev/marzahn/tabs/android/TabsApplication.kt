package dev.marzahn.tabs.android

import android.app.Application
import dev.marzahn.tabs.android.di.androidAppModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class TabsApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    startKoin {
      androidContext(this@TabsApplication)
      modules(androidAppModule)
    }
  }
}
