package dev.marzahn.tabs.ui.firstrun

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.first_run_alarms_body
import dev.marzahn.tabs.ui.resources.first_run_alarms_title
import dev.marzahn.tabs.ui.resources.first_run_notifications_body
import dev.marzahn.tabs.ui.resources.first_run_notifications_title
import dev.marzahn.tabs.ui.resources.first_run_welcome_body_privacy
import dev.marzahn.tabs.ui.resources.first_run_welcome_body_reminders
import dev.marzahn.tabs.ui.resources.first_run_welcome_disclaimer
import dev.marzahn.tabs.ui.resources.first_run_welcome_tagline
import dev.marzahn.tabs.ui.resources.first_run_welcome_title
import dev.marzahn.tabs.ui.resources.ic_alarm
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.resources.ic_notifications_active
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val WelcomeIconMinWindowHeight = 700.dp
private const val WELCOME_ICON_FONT_SCALE_LIMIT = 1.5f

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
  val labels = firstRunActionLabelResources(state.currentPage)
  val scrollState = key(state.currentIndex) { rememberScrollState() }
  val isWelcome = state.currentPage is FirstRunPageState.Welcome
  val contentWidth = Modifier
    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    .widthIn(max = sizes.maxContentWidth)
    .fillMaxWidth()
    .padding(horizontal = spacing.firstRunMargin)
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface)
      .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .then(contentWidth)
        .verticalScroll(scrollState)
        .padding(top = spacing.pageTop),
    ) {
      when (val page = state.currentPage) {
        FirstRunPageState.Welcome -> {
          WelcomePageBody()
          Spacer(modifier = Modifier.weight(1f))
          Text(
            text = stringResource(Res.string.first_run_welcome_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.screenMargin),
          )
        }
        is FirstRunPageState.Notifications -> NotificationsPageBody(page = page)
        is FirstRunPageState.ExactAlarms -> ExactAlarmsPageBody(page = page)
      }
    }
    HorizontalDivider(
      modifier = Modifier.drawWithContent {
        if (isWelcome && scrollState.canScrollForward) {
          drawContent()
        }
      },
      color = MaterialTheme.colorScheme.outlineVariant,
    )
    Box(modifier = contentWidth) {
      FirstRunActions(
        state = state,
        labels = labels,
        onPrimaryAction = onPrimaryAction,
        onSecondaryAction = onSecondaryAction,
      )
    }
  }
}

@Composable
@ReadOnlyComposable
private fun hasRoomForWelcomeIcon(): Boolean =
  LocalWindowInfo.current.containerDpSize.height >= WelcomeIconMinWindowHeight &&
    LocalDensity.current.fontScale < WELCOME_ICON_FONT_SCALE_LIMIT

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomePageBody() {
  val spacing = TabsTheme.spacing
  Column {
    if (hasRoomForWelcomeIcon()) {
      HeroBadge(
        shape = MaterialShapes.Pill.toShape(),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        icon = Res.drawable.ic_medication,
      )
      Spacer(modifier = Modifier.height(spacing.section))
    }
    Text(
      modifier = Modifier.semantics { heading() },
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

private data class PermissionPageSpec(
  val shape: Shape,
  val containerColor: Color,
  val contentColor: Color,
  val icon: DrawableResource,
  val title: StringResource,
  val body: StringResource,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NotificationsPageBody(page: FirstRunPageState.Notifications) {
  PermissionPageBody(
    spec = PermissionPageSpec(
      shape = MaterialShapes.Cookie4Sided.toShape(),
      containerColor = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      icon = Res.drawable.ic_notifications_active,
      title = Res.string.first_run_notifications_title,
      body = Res.string.first_run_notifications_body,
    ),
    footer = permissionPageFooter(page),
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExactAlarmsPageBody(page: FirstRunPageState.ExactAlarms) {
  PermissionPageBody(
    spec = PermissionPageSpec(
      shape = MaterialShapes.Slanted.toShape(),
      containerColor = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      icon = Res.drawable.ic_alarm,
      title = Res.string.first_run_alarms_title,
      body = Res.string.first_run_alarms_body,
    ),
    footer = permissionPageFooter(page),
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionPageBody(
  spec: PermissionPageSpec,
  footer: PermissionPageFooter,
) {
  val spacing = TabsTheme.spacing
  Column(modifier = Modifier.fillMaxWidth()) {
    HeroBadge(
      shape = spec.shape,
      containerColor = spec.containerColor,
      contentColor = spec.contentColor,
      icon = spec.icon,
    )
    Spacer(modifier = Modifier.height(spacing.section))
    Text(
      text = stringResource(spec.title),
      style = MaterialTheme.typography.headlineMediumEmphasized,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.screenMargin))
    Text(
      text = stringResource(spec.body),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    when (footer) {
      PermissionPageFooter.None -> Unit
      is PermissionPageFooter.Steps -> {
        Spacer(modifier = Modifier.height(spacing.screenMargin))
        Text(
          text = stringResource(footer.text),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      is PermissionPageFooter.DeniedNotice -> {
        Spacer(modifier = Modifier.height(spacing.firstRunMargin))
        DeniedNoticeCard(
          icon = footer.icon,
          title = stringResource(footer.title),
          body = stringResource(footer.body),
        )
      }
    }
  }
}

@Composable
internal fun HeroBadge(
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
  labels: FirstRunActionLabelResources,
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
      Text(text = stringResource(labels.primary))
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
        Text(text = stringResource(secondaryLabel))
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
