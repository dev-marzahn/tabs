package dev.marzahn.tabs.android.lock

import android.annotation.SuppressLint
import android.content.SharedPreferences
import dev.marzahn.tabs.logic.lock.AppLockStorage
import dev.marzahn.tabs.logic.lock.KeptAppLock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val APP_LOCK_PREFERENCES = "tabs_app_lock"
private const val KEY_ON = "app_lock_on"
private const val KEY_TURNED_ITSELF_OFF = "app_lock_turned_itself_off"

class PreferencesAppLockStorage(
  private val preferences: SharedPreferences,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AppLockStorage {
  override fun read(): KeptAppLock = when {
    preferences.getBoolean(KEY_ON, false) -> KeptAppLock.On
    preferences.getBoolean(KEY_TURNED_ITSELF_OFF, false) -> KeptAppLock.TurnedItselfOff
    else -> KeptAppLock.Off
  }

  @SuppressLint("UseKtx")
  override suspend fun keep(lock: KeptAppLock): Boolean = withContext(dispatcher) {
    preferences.edit()
      .putBoolean(KEY_ON, lock == KeptAppLock.On)
      .putBoolean(KEY_TURNED_ITSELF_OFF, lock == KeptAppLock.TurnedItselfOff)
      .commit()
  }
}
