package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.focusable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
import kotlin.time.Duration.Companion.seconds

internal enum class TodayNoticeKind(
  val icon: DrawableResource,
  val title: StringResource,
  val actionLabel: StringResource,
) {
  Restored(
    icon = Res.drawable.ic_settings_backup_restore,
    title = Res.string.home_notice_restored_title,
    actionLabel = Res.string.home_notice_restored_action,
  ),
  NotificationsOff(
    icon = Res.drawable.ic_notifications_off,
    title = Res.string.home_notice_notifications_title,
    actionLabel = Res.string.home_notice_notifications_action,
  ),
  ExactAlarmsOff(
    icon = Res.drawable.ic_alarm_off,
    title = Res.string.home_notice_alarms_title,
    actionLabel = Res.string.home_notice_alarms_action,
  ),
}

internal class TodayNotice(
  val kind: TodayNoticeKind,
  val body: String,
  val onAction: () -> Unit,
  val textModifier: Modifier,
)

internal class NoticeColors(val container: Color, val content: Color, val icon: Color, val action: Color)

internal sealed interface RestoreNotice {
  sealed interface OnScreen : RestoreNotice {
    val dataFrom: LocalDateTime
  }

  data object NeverShown : RestoreNotice
  data class Open(override val dataFrom: LocalDateTime) : OnScreen
  data class Closing(override val dataFrom: LocalDateTime, val closeButton: ItemUnderScreenReader) : OnScreen
  data object Closed : RestoreNotice
}

internal class TodayNotices(
  private val restore: RestoreNotice,
  private val shown: HomeNotices,
  private val is24Hour: Boolean,
  private val onCloseRestored: () -> Unit,
  private val restoredModifier: Modifier,
  private val nextItemModifier: Modifier,
) {
  val anyVisible = restore is RestoreNotice.OnScreen || shown.anyVisible
  val isRestoredClosed = restore == RestoreNotice.Closed
  val firstItemBelowModifier = if (shown.anyVisible) Modifier else nextItemModifier

  @Composable
  fun inOrder(onTurnOnNotifications: () -> Unit, onAllowExactAlarms: () -> Unit): List<TodayNotice> = buildList {
    if (restore is RestoreNotice.OnScreen) {
      val body = restoredBody(restore.dataFrom, is24Hour)
      add(TodayNotice(TodayNoticeKind.Restored, body, onCloseRestored, restoredModifier))
    }
    if (shown.notificationsOff) {
      val body = stringResource(Res.string.home_notice_notifications_body)
      add(TodayNotice(TodayNoticeKind.NotificationsOff, body, onTurnOnNotifications, nextItemModifier))
    }
    if (shown.exactAlarmsOff) {
      val body = stringResource(Res.string.home_notice_alarms_body)
      val textModifier = if (shown.notificationsOff) Modifier else nextItemModifier
      add(TodayNotice(TodayNoticeKind.ExactAlarmsOff, body, onAllowExactAlarms, textModifier))
    }
  }
}

@Composable
internal fun todayNotices(
  shown: HomeNotices,
  is24Hour: Boolean,
  onCloseRestoreNotice: () -> Unit,
  findItemUnderScreenReader: () -> ItemUnderScreenReader? = rememberFindItemUnderScreenReader(),
): TodayNotices {
  val nextItem = remember { FocusRequester() }
  val wholeNextItem = remember { BringIntoViewRequester() }
  val spaceBelow = remember { SpaceBelow() }
  val roomToReachNextItem = with(LocalDensity.current) { RoomToReachNextItem.toPx() }
  var afterTap by remember { mutableStateOf<RestoreNotice>(RestoreNotice.NeverShown) }
  val restore = shown.restoredDataFrom?.let(RestoreNotice::Open) ?: afterTap
  when (restore) {
    is RestoreNotice.Closing -> LaunchedEffect(restore) {
      spaceBelow.bringIntoView(roomToReachNextItem)
      wholeNextItem.bringIntoView()
      nextItem.requestFocusOnceReported()
      restore.closeButton.awaitScreenReaderLeaves()
      afterTap = RestoreNotice.Closed
    }
    RestoreNotice.Closed -> LaunchedEffect(nextItem) { nextItem.requestFocusOnceReported() }
    RestoreNotice.NeverShown, is RestoreNotice.Open -> Unit
  }
  val isNextItemFocusable = restore is RestoreNotice.Closing || restore == RestoreNotice.Closed
  return TodayNotices(
    restore = restore,
    shown = shown,
    is24Hour = is24Hour,
    onCloseRestored = {
      if (restore is RestoreNotice.Open) {
        afterTap = findItemUnderScreenReader()?.let { RestoreNotice.Closing(restore.dataFrom, it) }
          ?: RestoreNotice.Closed
        onCloseRestoreNotice()
      }
    },
    restoredModifier = spaceBelow.modifier,
    nextItemModifier = if (isNextItemFocusable) {
      Modifier.bringIntoViewRequester(wholeNextItem).focusableNextItem(nextItem)
    } else {
      Modifier
    },
  )
}

private const val FRAMES_UNTIL_LAYOUT_IS_REPORTED = 2

internal suspend fun FocusRequester.requestFocusOnceReported() {
  repeat(FRAMES_UNTIL_LAYOUT_IS_REPORTED) { withFrameNanos {} }
  requestFocus()
}

private val LongestWaitForScreenReader = 2.seconds

internal suspend fun ItemUnderScreenReader.awaitScreenReaderLeaves() {
  var now = withFrameNanos { it }
  val giveUpAt = now + LongestWaitForScreenReader.inWholeNanoseconds
  while (isStillUnderIt() && now < giveUpAt) now = withFrameNanos { it }
}

internal fun Modifier.focusableNextItem(requester: FocusRequester): Modifier = this
  .focusRequester(requester)
  .semantics(mergeDescendants = true) {}
  .focusable()

private val RoomToReachNextItem = 240.dp

private class SpaceBelow {
  private val requester = BringIntoViewRequester()
  private var top = 0f
  val modifier = Modifier.bringIntoViewRequester(requester).onSizeChanged { top = it.height.toFloat() }

  suspend fun bringIntoView(height: Float) =
    requester.bringIntoView(Rect(left = 0f, top = top, right = 1f, bottom = top + height))
}

@Composable
private fun restoredBody(dataFrom: LocalDateTime, is24Hour: Boolean) = stringResource(
  Res.string.home_notice_restored_body,
  stringResource(fullWeekdayRes(dataFrom.dayOfWeek)),
  formatLongDate(dataFrom.date),
  formatClockTime(dataFrom.time, is24Hour),
)

@Composable
internal fun noticeColors(kind: TodayNoticeKind) = when (kind) {
  TodayNoticeKind.Restored -> NoticeColors(
    container = MaterialTheme.colorScheme.surfaceContainerHigh,
    content = MaterialTheme.colorScheme.onSurface,
    icon = MaterialTheme.colorScheme.onSurfaceVariant,
    action = MaterialTheme.colorScheme.primary,
  )
  TodayNoticeKind.NotificationsOff, TodayNoticeKind.ExactAlarmsOff -> NoticeColors(
    container = MaterialTheme.colorScheme.tertiaryContainer,
    content = MaterialTheme.colorScheme.onTertiaryContainer,
    icon = MaterialTheme.colorScheme.onTertiaryContainer,
    action = MaterialTheme.colorScheme.onTertiaryContainer,
  )
}
