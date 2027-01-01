package dev.marzahn.tabs.android.lowstock

import dev.marzahn.tabs.logic.stock.LowStockAlarm
import dev.marzahn.tabs.logic.stock.LowStockNoticeStore
import dev.marzahn.tabs.logic.stock.LowStockNotices
import dev.marzahn.tabs.logic.stock.LowStockNotification
import dev.marzahn.tabs.logic.stock.LowStockNotifier
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val lowStockModule = module {
  single<LowStockNoticeStore> { FileLowStockNoticeStore(androidContext().noBackupFilesDir) }
  single<LowStockNotifier> { AndroidLowStockNotifier(androidContext()) }
  single<LowStockAlarm> { AndroidLowStockAlarm(androidContext()) }
  singleOf(::LowStockNotices)
  singleOf(::LowStockNotification)
}
