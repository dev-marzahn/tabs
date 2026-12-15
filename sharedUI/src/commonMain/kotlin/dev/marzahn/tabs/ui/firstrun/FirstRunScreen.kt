package dev.marzahn.tabs.ui.firstrun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.first_run_alarms_body
import dev.marzahn.tabs.ui.resources.first_run_alarms_denied_body
import dev.marzahn.tabs.ui.resources.first_run_alarms_denied_title
import dev.marzahn.tabs.ui.resources.first_run_alarms_steps
import dev.marzahn.tabs.ui.resources.first_run_alarms_title
import dev.marzahn.tabs.ui.resources.first_run_continue
import dev.marzahn.tabs.ui.resources.first_run_get_started
import dev.marzahn.tabs.ui.resources.first_run_not_now
import dev.marzahn.tabs.ui.resources.first_run_notifications_allow
import dev.marzahn.tabs.ui.resources.first_run_notifications_body
import dev.marzahn.tabs.ui.resources.first_run_notifications_denied_body
import dev.marzahn.tabs.ui.resources.first_run_notifications_denied_title
import dev.marzahn.tabs.ui.resources.first_run_notifications_title
import dev.marzahn.tabs.ui.resources.first_run_open_settings
import dev.marzahn.tabs.ui.resources.first_run_welcome_body_privacy
import dev.marzahn.tabs.ui.resources.first_run_welcome_body_reminders
import dev.marzahn.tabs.ui.resources.first_run_welcome_disclaimer
import dev.marzahn.tabs.ui.resources.first_run_welcome_tagline
import dev.marzahn.tabs.ui.resources.first_run_welcome_title
import dev.marzahn.tabs.ui.resources.ic_alarm
import dev.marzahn.tabs.ui.resources.ic_alarm_off
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.resources.ic_notifications_active
import dev.marzahn.tabs.ui.resources.ic_notifications_off
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FirstRunScreen(
  onComplete: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: FirstRunViewModel = koinViewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val currentOnComplete by rememberUpdatedState(onComplete)

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = state.canGoBack,
    onBackCompleted = viewModel::onBack,
  )

  LifecycleResumeEffect(viewModel) {
    viewModel.onResume()
    onPauseOrDispose { }
  }

  LaunchedEffect(state.completed) {
    if (state.completed) {
      currentOnComplete()
    }
  }

  FirstRunContent(
    state = state,
    onPrimaryAction = viewModel::onPrimaryAction,
    onSecondaryAction = viewModel::onSecondaryAction,
    modifier = modifier,
  )
}

@Composable
internal fun FirstRunContent(
  state: FirstRunUiState,
  onPrimaryAction: () -> Unit,
  onSecondaryAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val labels = pageActionLabels(state.currentPage)
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface)
      .safeDrawingPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = sizes.maxContentWidth)
        .fillMaxSize()
        .padding(horizontal = spacing.firstRunMargin),
    ) {
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      ) {
        Spacer(modifier = Modifier.height(spacing.pageTop))
        when (val page = state.currentPage) {
          FirstRunPageState.Welcome -> WelcomePageBody()
          is FirstRunPageState.Notifications -> NotificationsPageBody(denied = page.denied)
          is FirstRunPageState.ExactAlarms -> ExactAlarmsPageBody(denied = page.denied)
        }
      }

      if (state.currentPage is FirstRunPageState.Welcome) {
        Text(
          text = stringResource(Res.string.first_run_welcome_disclaimer),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = spacing.screenMargin),
        )
      }

      FirstRunActions(
        state = state,
        labels = labels,
        onPrimaryAction = onPrimaryAction,
        onSecondaryAction = onSecondaryAction,
      )
    }
  }
}

private data class FirstRunActionLabels(
  val primary: String,
  val secondary: String? = null,
)

@Composable
private fun pageActionLabels(
  page: FirstRunPageState,
): FirstRunActionLabels = when (page) {
  FirstRunPageState.Welcome -> FirstRunActionLabels(
    primary = stringResource(Res.string.first_run_get_started),
  )
  is FirstRunPageState.Notifications -> if (page.denied) {
    FirstRunActionLabels(
      primary = stringResource(Res.string.first_run_continue),
      secondary = stringResource(Res.string.first_run_open_settings),
    )
  } else {
    FirstRunActionLabels(
      primary = stringResource(Res.string.first_run_notifications_allow),
      secondary = stringResource(Res.string.first_run_not_now),
    )
  }
  is FirstRunPageState.ExactAlarms -> if (page.denied) {
    FirstRunActionLabels(
      primary = stringResource(Res.string.first_run_continue),
      secondary = stringResource(Res.string.first_run_open_settings),
    )
  } else {
    FirstRunActionLabels(
      primary = stringResource(Res.string.first_run_open_settings),
      secondary = stringResource(Res.string.first_run_not_now),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomePageBody() {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    HeroBadge(
      shape = MaterialShapes.Pill.toShape(),
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      icon = Res.drawable.ic_medication,
    )
    Spacer(modifier = Modifier.height(spacing.section))
    Text(
      text = stringResource(Res.string.first_run_welcome_title),
      style = MaterialTheme.typography.displaySmallEmphasized,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.medium))
    Text(
      text = stringResource(Res.string.first_run_welcome_tagline),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.extraLarge))
    Text(
      text = stringResource(Res.string.first_run_welcome_body_reminders),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(spacing.screenMargin))
    Text(
      text = stringResource(Res.string.first_run_welcome_body_privacy),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NotificationsPageBody(denied: Boolean) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    HeroBadge(
      shape = MaterialShapes.Cookie4Sided.toShape(),
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      icon = Res.drawable.ic_notifications_active,
    )
    Spacer(modifier = Modifier.height(spacing.section))
    Text(
      text = stringResource(Res.string.first_run_notifications_title),
      style = MaterialTheme.typography.headlineMediumEmphasized,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.screenMargin))
    Text(
      text = stringResource(Res.string.first_run_notifications_body),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (denied) {
      Spacer(modifier = Modifier.height(spacing.firstRunMargin))
      DeniedNoticeCard(
        icon = Res.drawable.ic_notifications_off,
        title = stringResource(Res.string.first_run_notifications_denied_title),
        body = stringResource(Res.string.first_run_notifications_denied_body),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExactAlarmsPageBody(denied: Boolean) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    HeroBadge(
      shape = MaterialShapes.Slanted.toShape(),
      containerColor = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      icon = Res.drawable.ic_alarm,
    )
    Spacer(modifier = Modifier.height(spacing.section))
    Text(
      text = stringResource(Res.string.first_run_alarms_title),
      style = MaterialTheme.typography.headlineMediumEmphasized,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.screenMargin))
    Text(
      text = stringResource(Res.string.first_run_alarms_body),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (denied) {
      Spacer(modifier = Modifier.height(spacing.firstRunMargin))
      DeniedNoticeCard(
        icon = Res.drawable.ic_alarm_off,
        title = stringResource(Res.string.first_run_alarms_denied_title),
        body = stringResource(Res.string.first_run_alarms_denied_body),
      )
    } else {
      Spacer(modifier = Modifier.height(spacing.screenMargin))
      Text(
        text = stringResource(Res.string.first_run_alarms_steps),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun HeroBadge(
  shape: Shape,
  containerColor: Color,
  contentColor: Color,
  icon: DrawableResource,
) {
  val sizes = TabsTheme.sizes
  Box(
    modifier = Modifier
      .size(sizes.heroBadge)
      .clip(shape)
      .background(containerColor),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      modifier = Modifier.size(sizes.heroIcon),
      tint = contentColor,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeniedNoticeCard(
  icon: DrawableResource,
  title: String,
  body: String,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Surface(
    shape = MaterialTheme.shapes.largeIncreased,
    color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(spacing.screenMargin),
      horizontalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
      Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier
          .padding(top = spacing.hairline)
          .size(sizes.noticeIcon),
      )
      Column(verticalArrangement = Arrangement.spacedBy(spacing.extraSmall)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          text = body,
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
  }
}

@Composable
private fun FirstRunActions(
  state: FirstRunUiState,
  labels: FirstRunActionLabels,
  onPrimaryAction: () -> Unit,
  onSecondaryAction: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = spacing.screenMargin, bottom = spacing.screenMargin),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (state.showPageDots) {
      PageDots(
        count = state.pageCount,
        currentIndex = state.currentIndex,
      )
      Spacer(modifier = Modifier.height(spacing.extraLarge))
    }

    Button(
      onClick = onPrimaryAction,
      shape = CircleShape,
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = sizes.mainButtonHeight),
    ) {
      Text(text = labels.primary)
    }

    val secondaryLabel = labels.secondary
    if (secondaryLabel != null) {
      Spacer(modifier = Modifier.height(spacing.small))
      TextButton(
        onClick = onSecondaryAction,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = sizes.minTouchTarget),
      ) {
        Text(text = secondaryLabel)
      }
    }
  }
}

@Composable
private fun PageDots(
  count: Int,
  currentIndex: Int,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Row(
    horizontalArrangement = Arrangement.spacedBy(spacing.small),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(count) { index ->
      val active = index == currentIndex
      Box(
        modifier = Modifier
          .height(sizes.pageDotHeight)
          .width(if (active) sizes.pageDotActiveWidth else sizes.pageDotHeight)
          .clip(CircleShape)
          .background(
            if (active) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.outlineVariant
            },
          ),
      )
    }
  }
}
