package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatLongDate
import dev.marzahn.tabs.ui.common.fullWeekdayRes
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_notice_alarms_action
import dev.marzahn.tabs.ui.resources.home_notice_alarms_body
import dev.marzahn.tabs.ui.resources.home_notice_alarms_title
import dev.marzahn.tabs.ui.resources.home_notice_notifications_action
import dev.marzahn.tabs.ui.resources.home_notice_notifications_body
import dev.marzahn.tabs.ui.resources.home_notice_notifications_title
import dev.marzahn.tabs.ui.resources.home_notice_restored_action
import dev.marzahn.tabs.ui.resources.home_notice_restored_body
import dev.marzahn.tabs.ui.resources.home_notice_restored_title
import dev.marzahn.tabs.ui.resources.ic_alarm_off
import dev.marzahn.tabs.ui.resources.ic_notifications_off
import dev.marzahn.tabs.ui.resources.ic_settings_backup_restore
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal class TodayNotice(
  val icon: DrawableResource,
  val title: StringResource,
  val body: String,
  val actionLabel: StringResource,
  val colors: NoticeColors,
  val onAction: () -> Unit,
)

internal class NoticeColors(val container: Color, val content: Color, val icon: Color, val action: Color)

internal class TodayNotices(
  val shown: HomeNotices,
  private val is24Hour: Boolean,
  private val onCloseRestored: () -> Unit,
  val isRestoredClosed: Boolean,
  val firstItemModifier: Modifier,
) {
  val firstItemBelowModifier = if (shown.anyVisible) Modifier else firstItemModifier

  @Composable
  fun inOrder(onTurnOnNotifications: () -> Unit, onAllowExactAlarms: () -> Unit): List<TodayNotice> = buildList {
    if (shown.restoredDataFrom != null) add(restoredNotice(shown.restoredDataFrom, is24Hour, onCloseRestored))
    if (shown.notificationsOff) add(notificationsOffNotice(onTurnOnNotifications))
    if (shown.exactAlarmsOff) add(exactAlarmsOffNotice(onAllowExactAlarms))
  }
}

@Composable
internal fun todayNotices(
  shown: HomeNotices,
  is24Hour: Boolean,
  onCloseRestoreNotice: () -> Unit,
): TodayNotices {
  val nextItem = remember { FocusRequester() }
  var hasTappedClose by remember { mutableStateOf(false) }
  val isClosed = hasTappedClose && shown.restoredDataFrom == null
  if (isClosed) {
    LaunchedEffect(nextItem) {
      awaitScreenReaderKnowsTheNewLayout()
      nextItem.requestFocus()
    }
  }
  return TodayNotices(
    shown = shown,
    is24Hour = is24Hour,
    onCloseRestored = {
      hasTappedClose = true
      onCloseRestoreNotice()
    },
    isRestoredClosed = isClosed,
    firstItemModifier = if (isClosed) Modifier.focusableNextItem(nextItem) else Modifier,
  )
}

private const val FRAMES_UNTIL_LAYOUT_IS_REPORTED = 2

private suspend fun awaitScreenReaderKnowsTheNewLayout() =
  repeat(FRAMES_UNTIL_LAYOUT_IS_REPORTED) { withFrameNanos {} }

private fun Modifier.focusableNextItem(requester: FocusRequester): Modifier = this
  .focusRequester(requester)
  .semantics(mergeDescendants = true) {}
  .focusable()

@Composable
private fun restoredNotice(dataFrom: LocalDateTime, is24Hour: Boolean, onClose: () -> Unit) = TodayNotice(
  icon = Res.drawable.ic_settings_backup_restore,
  title = Res.string.home_notice_restored_title,
  body = stringResource(
    Res.string.home_notice_restored_body,
    stringResource(fullWeekdayRes(dataFrom.dayOfWeek)),
    formatLongDate(dataFrom.date),
    formatClockTime(dataFrom.time, is24Hour),
  ),
  actionLabel = Res.string.home_notice_restored_action,
  colors = NoticeColors(
    container = MaterialTheme.colorScheme.surfaceContainerHigh,
    content = MaterialTheme.colorScheme.onSurface,
    icon = MaterialTheme.colorScheme.onSurfaceVariant,
    action = MaterialTheme.colorScheme.primary,
  ),
  onAction = onClose,
)

@Composable
private fun notificationsOffNotice(onTurnOn: () -> Unit) = TodayNotice(
  icon = Res.drawable.ic_notifications_off,
  title = Res.string.home_notice_notifications_title,
  body = stringResource(Res.string.home_notice_notifications_body),
  actionLabel = Res.string.home_notice_notifications_action,
  colors = permissionNoticeColors(),
  onAction = onTurnOn,
)

@Composable
private fun exactAlarmsOffNotice(onAllow: () -> Unit) = TodayNotice(
  icon = Res.drawable.ic_alarm_off,
  title = Res.string.home_notice_alarms_title,
  body = stringResource(Res.string.home_notice_alarms_body),
  actionLabel = Res.string.home_notice_alarms_action,
  colors = permissionNoticeColors(),
  onAction = onAllow,
)

@Composable
private fun permissionNoticeColors() = NoticeColors(
  container = MaterialTheme.colorScheme.tertiaryContainer,
  content = MaterialTheme.colorScheme.onTertiaryContainer,
  icon = MaterialTheme.colorScheme.onTertiaryContainer,
  action = MaterialTheme.colorScheme.onTertiaryContainer,
)
