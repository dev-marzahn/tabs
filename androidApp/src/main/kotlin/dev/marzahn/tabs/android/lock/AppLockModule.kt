package dev.marzahn.tabs.android.lock

import android.content.Context
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.BiometricAppLock
import dev.marzahn.tabs.logic.lock.OwnerPrompt
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.time.TimeSource

val appLockModule = module {
  single<TimeSource> { TimeSinceBoot }
  single<AppLockStorage> {
    PreferencesAppLockStorage(androidContext().getSharedPreferences(APP_LOCK_PREFERENCES, Context.MODE_PRIVATE))
  }
  single { SystemOwnerPrompt(androidContext()) } bind OwnerPrompt::class
  single { BiometricAppLock(get(), get(), get()) } bind AppLock::class
  single { ScreenWatch(androidContext(), get()) }
}
