package dev.marzahn.tabs.android.reminders

import android.app.Activity
import android.os.Bundle
import dev.marzahn.tabs.android.openTabsIntent
import org.koin.android.ext.android.get

class OpenOnceUnlockedActivity : Activity() {
  private lateinit var opening: UnlockWait

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    opening = application.onceUnlocked(get<FirstUnlock>()) {
      startActivity(openTabsIntent(this).putExtras(intent))
      finish()
    }
  }

  override fun onDestroy() {
    opening.cancel()
    super.onDestroy()
  }
}
