package dev.marzahn.tabs.ui.backup

import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_restore_damaged_body
import dev.marzahn.tabs.ui.resources.backup_restore_damaged_title
import dev.marzahn.tabs.ui.resources.backup_restore_newer_body
import dev.marzahn.tabs.ui.resources.backup_restore_newer_title
import dev.marzahn.tabs.ui.resources.backup_restore_not_tabs_body
import dev.marzahn.tabs.ui.resources.backup_restore_not_tabs_title
import dev.marzahn.tabs.ui.resources.backup_restore_unopened_body
import dev.marzahn.tabs.ui.resources.backup_restore_unopened_title
import dev.marzahn.tabs.ui.resources.ic_backup_broken_image
import dev.marzahn.tabs.ui.resources.ic_backup_cloud_off
import dev.marzahn.tabs.ui.resources.ic_backup_help
import dev.marzahn.tabs.ui.resources.ic_backup_system_update
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

enum class FileProblem(val icon: DrawableResource, val title: StringResource, val body: StringResource) {
  CouldNotBeOpened(
    icon = Res.drawable.ic_backup_cloud_off,
    title = Res.string.backup_restore_unopened_title,
    body = Res.string.backup_restore_unopened_body,
  ),
  Damaged(
    icon = Res.drawable.ic_backup_broken_image,
    title = Res.string.backup_restore_damaged_title,
    body = Res.string.backup_restore_damaged_body,
  ),
  NotATabsBackup(
    icon = Res.drawable.ic_backup_help,
    title = Res.string.backup_restore_not_tabs_title,
    body = Res.string.backup_restore_not_tabs_body,
  ),
  FromNewerTabs(
    icon = Res.drawable.ic_backup_system_update,
    title = Res.string.backup_restore_newer_title,
    body = Res.string.backup_restore_newer_body,
  ),
}
