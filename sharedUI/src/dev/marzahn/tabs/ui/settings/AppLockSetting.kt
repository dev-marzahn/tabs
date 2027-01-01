package dev.marzahn.tabs.ui.settings

import dev.marzahn.tabs.logic.lock.UnlockMeans
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.settings_lock_off_body
import dev.marzahn.tabs.ui.resources.settings_lock_off_none_set_up_body
import dev.marzahn.tabs.ui.resources.settings_lock_off_none_usable_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_no_screen_lock_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_none_set_up_body
import dev.marzahn.tabs.ui.resources.settings_lock_on_none_usable_body
import org.jetbrains.compose.resources.StringResource

internal data class AppLockSetting(
  val isOn: Boolean,
  private val unlockMeans: UnlockMeans,
  private val isBiometricPossible: Boolean,
) {
  val canBeChanged = isOn || unlockMeans == UnlockMeans.UsableBiometric

  val line: StringResource = if (isOn) lineWhenOn() else lineWhenOff()

  private fun lineWhenOn() = when (unlockMeans) {
    UnlockMeans.UsableBiometric -> Res.string.settings_lock_on_body
    UnlockMeans.NoBiometricSetUp -> Res.string.settings_lock_on_none_set_up_body
    UnlockMeans.NoUsableBiometric -> Res.string.settings_lock_on_none_usable_body
    UnlockMeans.NoScreenLock -> Res.string.settings_lock_on_no_screen_lock_body
  }

  private fun lineWhenOff() = when {
    canBeChanged -> Res.string.settings_lock_off_body
    isBiometricPossible -> Res.string.settings_lock_off_none_set_up_body
    else -> Res.string.settings_lock_off_none_usable_body
  }
}
