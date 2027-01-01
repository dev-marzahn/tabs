package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import dev.marzahn.tabs.android.MainActivity

internal fun launchTabsWithIntentMatchingAReminderTap(): ActivityScenario<MainActivity> =
  ActivityScenario.launch(Intent(ApplicationProvider.getApplicationContext<Context>(), MainActivity::class.java))
