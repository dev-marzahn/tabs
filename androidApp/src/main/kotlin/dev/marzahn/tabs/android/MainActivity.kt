package dev.marzahn.tabs.android

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import dev.marzahn.tabs.android.permissions.NotificationPermissionRelay
import dev.marzahn.tabs.ui.App
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.FirstRun
import dev.marzahn.tabs.ui.navigation.Home
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
  private val firstRunStorage: FirstRunStorage by inject()
  private val notificationRelay: NotificationPermissionRelay by inject()

  private val notificationPermissionLauncher = registerForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    notificationRelay.deliverResult(granted)
  }

  private val launchNotificationPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    notificationRelay.bindTo(lifecycle, launchNotificationPermission)
    val initialRoute = if (firstRunStorage.isCompleted()) Home else FirstRun
    setContent {
      App(initialRoute = initialRoute)
    }
  }
}
