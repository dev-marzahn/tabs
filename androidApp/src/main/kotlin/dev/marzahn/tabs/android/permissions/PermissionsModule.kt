package dev.marzahn.tabs.android.permissions

import dev.marzahn.tabs.ui.firstrun.ReminderPermissions
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val permissionsModule = module {
  singleOf(::NotificationPermissionRelay)
  single { AndroidReminderPermissions(androidContext(), get()) } bind ReminderPermissions::class
}
