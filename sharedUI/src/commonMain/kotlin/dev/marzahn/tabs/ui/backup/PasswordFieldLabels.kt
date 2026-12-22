package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_password
import dev.marzahn.tabs.ui.resources.backup_password_hide
import dev.marzahn.tabs.ui.resources.backup_password_show
import dev.marzahn.tabs.ui.resources.backup_repeated_password
import dev.marzahn.tabs.ui.resources.backup_repeated_password_hide
import dev.marzahn.tabs.ui.resources.backup_repeated_password_show
import org.jetbrains.compose.resources.StringResource

internal enum class PasswordFieldLabels(val field: StringResource, val show: StringResource, val hide: StringResource) {
  Password(
    field = Res.string.backup_password,
    show = Res.string.backup_password_show,
    hide = Res.string.backup_password_hide,
  ),
  RepeatedPassword(
    field = Res.string.backup_repeated_password,
    show = Res.string.backup_repeated_password_show,
    hide = Res.string.backup_repeated_password_hide,
  ),
}
