package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.ui.common.BadgeTone
import dev.marzahn.tabs.ui.common.BadgedMessage
import dev.marzahn.tabs.ui.common.CenteredText
import dev.marzahn.tabs.ui.common.FirstLineIcon
import dev.marzahn.tabs.ui.common.MedicationBadge
import dev.marzahn.tabs.ui.common.MovingItem
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.movingItem
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_all_archived_body
import dev.marzahn.tabs.ui.resources.home_all_archived_title
import dev.marzahn.tabs.ui.resources.home_empty_body
import dev.marzahn.tabs.ui.resources.home_empty_other_phone
import dev.marzahn.tabs.ui.resources.home_empty_restore_backup
import dev.marzahn.tabs.ui.resources.home_empty_title
import dev.marzahn.tabs.ui.resources.ic_settings_backup_restore
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun MutableList<MovingItem>.noticeItems(notices: List<TodayNotice>) {
  notices.forEachIndexed { index, notice ->
    movingItem(key = "notice:${notice.kind}") {
      CardGap(isFirstCard = index == 0)
      NoticeCard(
        icon = notice.kind.icon,
        text = { NoticeText(notice.kind.title, notice.body, notice.textModifier) },
        actionLabel = stringResource(notice.kind.actionLabel),
        colors = noticeColors(notice.kind),
        onAction = notice.onAction,
      )
    }
  }
}

@Composable
internal fun CardGap(isFirstCard: Boolean) {
  Spacer(Modifier.height(with(TabsTheme.spacing) { if (isFirstCard) large else medium }))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoticeText(
  title: StringResource,
  body: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
    Text(
      text = stringResource(title),
      style = MaterialTheme.typography.titleSmallEmphasized,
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
        FirstLineIcon(icon, sizes.noticeIcon, tint = colors.icon)
        Spacer(modifier = Modifier.width(spacing.medium))
        Box(modifier = Modifier.weight(1f)) { text() }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TabsButton(TabsButtonStyle.Text, onAction) {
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

@Composable
internal fun EmptyTodayContent(
  allArchived: Boolean,
  modifier: Modifier = Modifier,
) {
  val title = if (allArchived) Res.string.home_all_archived_title else Res.string.home_empty_title
  val body = if (allArchived) Res.string.home_all_archived_body else Res.string.home_empty_body
  BadgedMessage(
    title = stringResource(title),
    body = stringResource(body),
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = TabsTheme.spacing.extraExtraLarge),
  ) {
    MedicationBadge(BadgeTone.Neutral, Modifier.testTag(EMPTY_TODAY_PILL_BADGE_TAG))
  }
}

@Composable
internal fun RestoreOffer(onRestoreBackup: () -> Unit) {
  val margin = TabsTheme.spacing.extraExtraLarge
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = margin, top = TabsTheme.sizes.emptyRestoreGap, end = margin),
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    CenteredText(
      stringResource(Res.string.home_empty_other_phone),
      MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TabsButton(
      label = stringResource(Res.string.home_empty_restore_backup),
      onClick = onRestoreBackup,
      style = TabsButtonStyle.Outlined,
      icon = Res.drawable.ic_settings_backup_restore,
    )
  }
}
