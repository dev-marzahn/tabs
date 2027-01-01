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
import kotlin.test.Test
import kotlin.test.assertEquals

class FirstRunActionLabelsTest {

  @Test
  fun welcomePageShowsGetStartedWithNoSecondaryAction() {
    assertEquals(
      FirstRunActionLabelResources(primary = Res.string.first_run_get_started, secondary = null),
      firstRunActionLabelResources(FirstRunPageState.Welcome),
    )
  }

  @Test
  fun permissionPagesSwitchLabelsWhenDenied() {
    assertEquals(
      FirstRunActionLabelResources(
        primary = Res.string.first_run_notifications_allow,
        secondary = Res.string.first_run_not_now,
      ),
      firstRunActionLabelResources(FirstRunPageState.Notifications(denied = false)),
    )
    assertEquals(
      FirstRunActionLabelResources(
        primary = Res.string.first_run_continue,
        secondary = Res.string.first_run_open_settings,
      ),
      firstRunActionLabelResources(FirstRunPageState.Notifications(denied = true)),
    )
    assertEquals(
      FirstRunActionLabelResources(
        primary = Res.string.first_run_open_settings,
        secondary = Res.string.first_run_not_now,
      ),
      firstRunActionLabelResources(FirstRunPageState.ExactAlarms(denied = false)),
    )
    assertEquals(
      FirstRunActionLabelResources(
        primary = Res.string.first_run_continue,
        secondary = Res.string.first_run_open_settings,
      ),
      firstRunActionLabelResources(FirstRunPageState.ExactAlarms(denied = true)),
    )
  }

  @Test
  fun permissionPagesShowStepsOnlyForAllowedExactAlarmsAndDeniedNoticeWhenDenied() {
    assertEquals(
      PermissionPageFooter.None,
      permissionPageFooter(FirstRunPageState.Welcome),
    )
    assertEquals(
      PermissionPageFooter.None,
      permissionPageFooter(FirstRunPageState.Notifications(denied = false)),
    )
    assertEquals(
      PermissionPageFooter.DeniedNotice(
        icon = Res.drawable.ic_notifications_off,
        title = Res.string.first_run_notifications_denied_title,
        body = Res.string.first_run_notifications_denied_body,
      ),
      permissionPageFooter(FirstRunPageState.Notifications(denied = true)),
    )
    assertEquals(
      PermissionPageFooter.Steps(Res.string.first_run_alarms_steps),
      permissionPageFooter(FirstRunPageState.ExactAlarms(denied = false)),
    )
    assertEquals(
      PermissionPageFooter.DeniedNotice(
        icon = Res.drawable.ic_alarm_off,
        title = Res.string.first_run_alarms_denied_title,
        body = Res.string.first_run_alarms_denied_body,
      ),
      permissionPageFooter(FirstRunPageState.ExactAlarms(denied = true)),
    )
  }
}
