package dev.marzahn.tabs.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import dev.marzahn.tabs.logic.lock.TurnOnWords
import dev.marzahn.tabs.ui.common.SwitchRow
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_addmed_lock
import dev.marzahn.tabs.ui.resources.settings_lock
import dev.marzahn.tabs.ui.resources.settings_lock_turn_off_title
import dev.marzahn.tabs.ui.resources.settings_lock_turn_on_cancel
import dev.marzahn.tabs.ui.resources.settings_lock_turn_on_text
import dev.marzahn.tabs.ui.resources.settings_lock_turn_on_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AppLockRow(
  setting: AppLockSetting,
  shape: Shape,
  onTurnOn: (TurnOnWords) -> Unit,
  onTurnOff: (promptTitle: String) -> Unit,
) {
  val turnOnWords = TurnOnWords(
    title = stringResource(Res.string.settings_lock_turn_on_title),
    text = stringResource(Res.string.settings_lock_turn_on_text),
    cancel = stringResource(Res.string.settings_lock_turn_on_cancel),
  )
  val turnOffTitle = stringResource(Res.string.settings_lock_turn_off_title)
  SwitchRow(
    label = stringResource(Res.string.settings_lock),
    subtitle = stringResource(setting.line),
    icon = Res.drawable.ic_addmed_lock,
    checked = setting.isOn,
    shape = shape,
    enabled = setting.canBeChanged,
    onCheckedChange = { turnOn -> if (turnOn) onTurnOn(turnOnWords) else onTurnOff(turnOffTitle) },
  )
}
