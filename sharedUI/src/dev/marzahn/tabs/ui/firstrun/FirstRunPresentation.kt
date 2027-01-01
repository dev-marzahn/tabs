package dev.marzahn.tabs.ui.firstrun

import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.first_run_alarms_denied_body
import dev.marzahn.tabs.ui.resources.first_run_alarms_denied_title
import dev.marzahn.tabs.ui.resources.first_run_alarms_steps
import dev.marzahn.tabs.ui.resources.first_run_continue
import dev.marzahn.tabs.ui.resources.first_run_get_started
import dev.marzahn.tabs.ui.resources.first_run_not_now
import dev.marzahn.tabs.ui.resources.first_run_notifications_allow
import dev.marzahn.tabs.ui.resources.first_run_notifications_denied_body
import dev.marzahn.tabs.ui.resources.first_run_notifications_denied_title
import dev.marzahn.tabs.ui.resources.first_run_open_settings
import dev.marzahn.tabs.ui.resources.ic_alarm_off
import dev.marzahn.tabs.ui.resources.ic_notifications_off
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

internal data class FirstRunActionLabelResources(
  val primary: StringResource,
  val secondary: StringResource? = null,
)

internal sealed interface PermissionPageFooter {
  data object None : PermissionPageFooter

  data class Steps(val text: StringResource) : PermissionPageFooter

  data class DeniedNotice(
    val icon: DrawableResource,
    val title: StringResource,
    val body: StringResource,
  ) : PermissionPageFooter
}

private val DENIED_ACTION_LABELS = FirstRunActionLabelResources(
  primary = Res.string.first_run_continue,
  secondary = Res.string.first_run_open_settings,
)

internal fun firstRunActionLabelResources(
  page: FirstRunPageState,
): FirstRunActionLabelResources = when (page) {
  FirstRunPageState.Welcome -> FirstRunActionLabelResources(
    primary = Res.string.first_run_get_started,
  )
  is FirstRunPageState.Notifications if page.denied -> DENIED_ACTION_LABELS
  is FirstRunPageState.Notifications -> FirstRunActionLabelResources(
    primary = Res.string.first_run_notifications_allow,
    secondary = Res.string.first_run_not_now,
  )
  is FirstRunPageState.ExactAlarms if page.denied -> DENIED_ACTION_LABELS
  is FirstRunPageState.ExactAlarms -> FirstRunActionLabelResources(
    primary = Res.string.first_run_open_settings,
    secondary = Res.string.first_run_not_now,
  )
}

internal fun permissionPageFooter(
  page: FirstRunPageState,
): PermissionPageFooter = when (page) {
  FirstRunPageState.Welcome -> PermissionPageFooter.None
  is FirstRunPageState.Notifications if page.denied -> PermissionPageFooter.DeniedNotice(
    icon = Res.drawable.ic_notifications_off,
    title = Res.string.first_run_notifications_denied_title,
    body = Res.string.first_run_notifications_denied_body,
  )
  is FirstRunPageState.Notifications -> PermissionPageFooter.None
  is FirstRunPageState.ExactAlarms if page.denied -> PermissionPageFooter.DeniedNotice(
    icon = Res.drawable.ic_alarm_off,
    title = Res.string.first_run_alarms_denied_title,
    body = Res.string.first_run_alarms_denied_body,
  )
  is FirstRunPageState.ExactAlarms -> PermissionPageFooter.Steps(
    text = Res.string.first_run_alarms_steps,
  )
}
