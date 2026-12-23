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
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.ui.common.CenteredMessage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_all_archived_body
import dev.marzahn.tabs.ui.resources.home_all_archived_title
import dev.marzahn.tabs.ui.resources.home_empty_body
import dev.marzahn.tabs.ui.resources.home_empty_title
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NoticesColumn(
  notices: TodayNotices,
  onTurnOnNotifications: () -> Unit,
  onAllowExactAlarms: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium),
  ) {
    notices.inOrder(onTurnOnNotifications, onAllowExactAlarms).forEachIndexed { index, notice ->
      NoticeCard(
        icon = notice.icon,
        text = {
          NoticeText(
            title = notice.title,
            body = notice.body,
            modifier = if (index == 0) notices.firstItemModifier else Modifier,
          )
        },
        actionLabel = stringResource(notice.actionLabel),
        colors = notice.colors,
        onAction = notice.onAction,
      )
    }
  }
}

@Composable
private fun NoticeText(
  title: StringResource,
  body: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
    Text(
      text = stringResource(title),
      style = MaterialTheme.typography.titleSmall,
    )
    Spacer(modifier = Modifier.height(TabsTheme.spacing.hairline))
    Text(
      text = body,
      style = MaterialTheme.typography.bodyMedium,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoticeCard(
  icon: DrawableResource,
  text: @Composable () -> Unit,
  actionLabel: String,
  colors: NoticeColors,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.largeIncreased,
    color = colors.container,
    contentColor = colors.content,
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
          tint = colors.icon,
        )
        Spacer(modifier = Modifier.width(spacing.medium))
        Box(modifier = Modifier.weight(1f)) { text() }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onAction) {
          Text(
            text = actionLabel,
            color = colors.action,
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
    CenteredMessage(title = stringResource(title), body = stringResource(body))
  }
}
