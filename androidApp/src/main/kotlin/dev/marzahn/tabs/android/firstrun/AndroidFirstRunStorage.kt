package dev.marzahn.tabs.android.firstrun

import android.content.Context
import androidx.core.content.edit
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage

private const val PREFS_NAME = "tabs_first_run"
private const val KEY_COMPLETED = "first_run_completed"

class AndroidFirstRunStorage(
  context: Context,
) : FirstRunStorage {

  private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  override fun isCompleted(): Boolean = preferences.getBoolean(KEY_COMPLETED, false)

  override fun markCompleted() {
    preferences.edit { putBoolean(KEY_COMPLETED, true) }
  }
}
