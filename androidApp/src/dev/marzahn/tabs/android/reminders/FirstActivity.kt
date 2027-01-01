package dev.marzahn.tabs.android.reminders

import android.app.Activity
import android.app.Application
import android.os.Bundle

internal fun Application.onFirstActivity(action: () -> Unit) =
  registerActivityLifecycleCallbacks(FirstActivity(application = this, action))

private class FirstActivity(
  private val application: Application,
  private val action: () -> Unit,
) : Application.ActivityLifecycleCallbacks {
  override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
    application.unregisterActivityLifecycleCallbacks(this)
    action()
  }

  override fun onActivityStarted(activity: Activity) = Unit
  override fun onActivityResumed(activity: Activity) = Unit
  override fun onActivityPaused(activity: Activity) = Unit
  override fun onActivityStopped(activity: Activity) = Unit
  override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
  override fun onActivityDestroyed(activity: Activity) = Unit
}
