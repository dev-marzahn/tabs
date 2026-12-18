package dev.marzahn.tabs.ui.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun installedVersionName(): String {
  val context = LocalContext.current
  return remember(context) {
    checkNotNull(context.packageManager.getPackageInfo(context.packageName, 0).versionName)
  }
}
