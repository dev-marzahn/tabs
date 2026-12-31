package dev.marzahn.tabs.android

import android.content.BroadcastReceiver
import dev.marzahn.tabs.android.di.ApplicationScope
import org.koin.core.Koin
import org.koin.core.context.GlobalContext

internal fun BroadcastReceiver.workInBackground(work: suspend (Koin) -> Unit) {
  val koin = GlobalContext.get()
  val pendingResult = goAsync()
  koin.get<ApplicationScope>().launch {
    try {
      work(koin)
    } finally {
      pendingResult.finish()
    }
  }
}
