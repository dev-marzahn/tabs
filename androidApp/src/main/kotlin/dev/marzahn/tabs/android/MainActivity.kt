package dev.marzahn.tabs.android

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import dev.marzahn.tabs.android.backup.SystemFilePicker
import dev.marzahn.tabs.android.di.ApplicationScope
import dev.marzahn.tabs.android.lock.FrontWatch
import dev.marzahn.tabs.android.lock.ScreenWatch
import dev.marzahn.tabs.android.lock.SystemOwnerPrompt
import dev.marzahn.tabs.android.lock.coverContentsWhile
import dev.marzahn.tabs.android.lock.hideFromRecentAppsAndScreenshotsWhile
import dev.marzahn.tabs.android.lowstock.LowStockIntents
import dev.marzahn.tabs.android.permissions.NotificationPermissionRelay
import dev.marzahn.tabs.android.permissions.NotificationQuestion
import dev.marzahn.tabs.android.reminders.ReminderIntents
import dev.marzahn.tabs.android.reminders.ReminderRoutes
import dev.marzahn.tabs.logic.lock.AppLock
import dev.marzahn.tabs.logic.stock.LowStockNotification
import dev.marzahn.tabs.ui.App
import dev.marzahn.tabs.ui.backup.BackupSaver
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
  private val firstRunStorage: FirstRunStorage by inject()
  private val notificationRelay: NotificationPermissionRelay by inject()
  private val filePicker: SystemFilePicker by inject()
  private val backupSaver: BackupSaver by inject()
  private val navigator: TabsNavigator by inject()
  private val appLock: AppLock by inject()
  private val screenWatch: ScreenWatch by inject()
  private val frontWatch: FrontWatch by inject()
  private val ownerPrompt: SystemOwnerPrompt by inject()
  private val applicationScope: ApplicationScope by inject()
  private val lowStockNotification: LowStockNotification by inject()

  private val notificationQuestion: NotificationQuestion by viewModels()

  private val notificationPermissionLauncher = registerForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    notificationQuestion.answer(granted)
    if (granted) applicationScope.launch { lowStockNotification.updateAndShowIfMissing() }
  }

  private val launchNotificationPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    dropInsetsLeftOverByTheirAnimations()
    keepClearedFocusOffTheFieldsInTouchMode()
    hideFromRecentAppsAndScreenshotsWhile(appLock.isOn)
    lifecycle.addObserver(screenWatch)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      frontWatch.bindTo(this)
      coverContentsWhile(frontWatch.isTabsBehind, appLock)
    }
    ownerPrompt.bindTo(this)
    notificationRelay.bindTo(lifecycle) { notificationQuestion.ask(launchNotificationPermission) }
    backupSaver.recoverAfterStop()
    filePicker.bindTo(this, onPlaceChosenAfterStop = backupSaver::placeChosenAfterStop)
    val isNewlyOpened = savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
    val initialRoute = ReminderRoutes.resolveInitialRoute(
      dueAtIso = intent.takeIf { isNewlyOpened }?.getStringExtra(ReminderIntents.EXTRA_DUE_AT_ISO),
      firstRunCompleted = firstRunStorage.isCompleted(),
    )
    setContent {
      App(initialRoute = initialRoute)
    }
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
    super.onTopResumedActivityChanged(isTopResumedActivity)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) frontWatch.topResumedChanged(isTopResumedActivity)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.action == LowStockIntents.ACTION_SHOW_TODAY) {
      navigator.showTopOfToday()
    } else {
      ReminderRoutes.parseDoseAnswerRoute(intent)?.let(navigator::showAtOnce)
    }
  }
}
