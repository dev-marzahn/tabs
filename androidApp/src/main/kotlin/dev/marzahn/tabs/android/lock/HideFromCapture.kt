package dev.marzahn.tabs.android.lock

import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal fun ComponentActivity.hideFromRecentAppsAndScreenshotsWhile(isLockOn: StateFlow<Boolean>) {
  lifecycleScope.launch {
    isLockOn.collect { isOn -> window.setFlags(if (isOn) FLAG_SECURE else 0, FLAG_SECURE) }
  }
}
