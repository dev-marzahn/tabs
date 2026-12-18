package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_all_archived_body
import dev.marzahn.tabs.ui.resources.home_all_archived_title
import dev.marzahn.tabs.ui.resources.home_empty_body
import dev.marzahn.tabs.ui.resources.home_empty_title
import dev.marzahn.tabs.ui.resources.home_notice_alarms_action
import dev.marzahn.tabs.ui.resources.home_notice_alarms_body
import dev.marzahn.tabs.ui.resources.home_notice_alarms_title
import dev.marzahn.tabs.ui.resources.home_notice_notifications_action
import dev.marzahn.tabs.ui.resources.home_notice_notifications_body
import dev.marzahn.tabs.ui.resources.home_notice_notifications_title
import dev.marzahn.tabs.ui.resources.ic_alarm_off
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.resources.ic_notifications_off
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NoticesColumn(
  notices: HomeNotices,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium),
  ) {
    if (notices.notificationsOff) {
      NoticeCard(
        icon = Res.drawable.ic_notifications_off,
        title = stringResource(Res.string.home_notice_notifications_title),
        body = stringResource(Res.string.home_notice_notifications_body),
        actionLabel = stringResource(Res.string.home_notice_notifications_action),
        onAction = onTurnOnNotifications,
      )
    }
    if (notices.exactAlarmsOff) {
      NoticeCard(
        icon = Res.drawable.ic_alarm_off,
        title = stringResource(Res.string.home_notice_alarms_title),
        body = stringResource(Res.string.home_notice_alarms_body),
        actionLabel = stringResource(Res.string.home_notice_alarms_action),
        onAction = onAllowExactAlarms,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NoticeCard(
  icon: DrawableResource,
  title: String,
  body: String,
  actionLabel: String,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.largeIncreased,
    color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = spacing.large, top = spacing.large, end = spacing.medium, bottom = spacing.small),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          painter = painterResource(icon),
          contentDescription = null,
          modifier = Modifier
            .padding(top = spacing.hairline)
            .size(sizes.noticeIcon),
        )
        Spacer(modifier = Modifier.width(spacing.medium))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
          )
          Spacer(modifier = Modifier.height(spacing.hairline))
          Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onAction) {
          Text(
            text = actionLabel,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
      }
    }
  }
}

const val EMPTY_TODAY_PILL_BADGE_TAG = "empty_today_pill_badge"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EmptyTodayContent(
  allArchived: Boolean,
  modifier: Modifier = Modifier,
) {
  val title = if (allArchived) Res.string.home_all_archived_title else Res.string.home_empty_title
  val body = if (allArchived) Res.string.home_all_archived_body else Res.string.home_empty_body
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = spacing.extraExtraLarge),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .testTag(EMPTY_TODAY_PILL_BADGE_TAG)
        .size(sizes.heroBadge)
        .clip(MaterialShapes.Pill.toShape())
        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_medication),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(sizes.heroIcon),
      )
    }
    Spacer(modifier = Modifier.height(spacing.extraExtraLarge))
    Text(
      text = stringResource(title),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(spacing.small))
    Text(
      text = stringResource(body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(max = sizes.emptyBodyMaxWidth),
    )
  }
}
