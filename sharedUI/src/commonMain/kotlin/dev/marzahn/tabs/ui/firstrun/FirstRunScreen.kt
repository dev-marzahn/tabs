package dev.marzahn.tabs.ui.firstrun

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.tabs.ui.common.BadgeTone
import dev.marzahn.tabs.ui.common.FirstLineIcon
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.HelpText
import dev.marzahn.tabs.ui.common.HeroBadge
import dev.marzahn.tabs.ui.common.MedicationBadge
import dev.marzahn.tabs.ui.common.SecondaryText
import dev.marzahn.tabs.ui.common.safeContentWidth
import dev.marzahn.tabs.ui.navigation.MovingSteps
import dev.marzahn.tabs.ui.navigation.PageMovement
import dev.marzahn.tabs.ui.navigation.SystemBackHandler
import dev.marzahn.tabs.ui.navigation.ignoreSecondTapAtTheSamePlace
import dev.marzahn.tabs.ui.navigation.untouchableWhile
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
import dev.marzahn.tabs.ui.resources.ic_notifications_active
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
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

  SystemBackHandler(isEnabled = state.canGoBack, onBack = viewModel::onBack)

  LifecycleResumeEffect(viewModel) {
    viewModel.onResume()
    onPauseOrDispose { }
  }

  LaunchedEffect(state.completed) {
    if (state.completed) {
      currentOnComplete()
    }
  }

  val movement = remember { PageMovement() }
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.surface)
      .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
      .ignoreSecondTapAtTheSamePlace()
      .untouchableWhile(movement.isUnderway),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    MovingSteps(
      step = state,
      positionOf = FirstRunUiState::currentIndex,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      movement = movement,
      keyOf = FirstRunUiState::currentIndex,
    ) { shown ->
      when (val page = shown.currentPage) {
        FirstRunPageState.Welcome -> WelcomePage()
        is FirstRunPageState.Notifications -> NotificationsPage(page)
        is FirstRunPageState.ExactAlarms -> ExactAlarmsPage(page)
      }
    }
    FirstRunActions(
      state = state,
      onPrimaryAction = viewModel::onPrimaryAction,
      onSecondaryAction = viewModel::onSecondaryAction,
      modifier = Modifier.firstRunContentWidth(),
    )
  }
}

@Composable
private fun Modifier.firstRunContentWidth(): Modifier =
  safeContentWidth().padding(horizontal = TabsTheme.spacing.firstRunMargin)

@Composable
private fun ScrollingPage(
  scrollState: ScrollState = rememberScrollState(),
  content: @Composable ColumnScope.() -> Unit,
) = Column(
  modifier = Modifier
    .fillMaxSize()
    .verticalScroll(scrollState)
    .firstRunContentWidth()
    .padding(top = TabsTheme.spacing.pageTop),
  content = content,
)

@Composable
@ReadOnlyComposable
private fun hasRoomForWelcomeIcon(): Boolean =
  LocalWindowInfo.current.containerDpSize.height >= WelcomeIconMinWindowHeight &&
    LocalDensity.current.fontScale < WELCOME_ICON_FONT_SCALE_LIMIT

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WelcomePage() {
  val spacing = TabsTheme.spacing
  val scrollState = rememberScrollState()
  Box {
    ScrollingPage(scrollState) {
      if (hasRoomForWelcomeIcon()) {
        MedicationBadge(BadgeTone.Primary)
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
      Column(verticalArrangement = Arrangement.spacedBy(spacing.screenMargin)) {
        SecondaryText(stringResource(Res.string.first_run_welcome_body_reminders))
        SecondaryText(stringResource(Res.string.first_run_welcome_body_privacy))
      }
      Spacer(modifier = Modifier.weight(1f))
      HelpText(
        stringResource(Res.string.first_run_welcome_disclaimer),
        Modifier.padding(top = spacing.screenMargin),
      )
    }
    HorizontalDivider(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .drawWithContent { if (scrollState.canScrollForward) drawContent() },
      color = MaterialTheme.colorScheme.outlineVariant,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NotificationsPage(page: FirstRunPageState.Notifications) {
  PermissionPage(
    spec = PermissionPageSpec(
      shape = MaterialShapes.Cookie4Sided.toShape(),
      tone = BadgeTone.Secondary,
      icon = Res.drawable.ic_notifications_active,
      title = Res.string.first_run_notifications_title,
      body = Res.string.first_run_notifications_body,
    ),
    footer = permissionPageFooter(page),
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExactAlarmsPage(page: FirstRunPageState.ExactAlarms) {
  PermissionPage(
    spec = PermissionPageSpec(
      shape = MaterialShapes.Slanted.toShape(),
      tone = BadgeTone.Tertiary,
      icon = Res.drawable.ic_alarm,
      title = Res.string.first_run_alarms_title,
      body = Res.string.first_run_alarms_body,
    ),
    footer = permissionPageFooter(page),
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionPage(
  spec: PermissionPageSpec,
  footer: PermissionPageFooter?,
) {
  val spacing = TabsTheme.spacing
  ScrollingPage {
    HeroBadge(spec.icon, spec.shape, spec.tone)
    Spacer(modifier = Modifier.height(spacing.section))
    Text(
      text = stringResource(spec.title),
      style = MaterialTheme.typography.headlineMediumEmphasized,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(spacing.screenMargin))
    SecondaryText(stringResource(spec.body))
    FormPart(shown = footer) { shownFooter ->
      when (shownFooter) {
        is PermissionPageFooter.Steps -> Box(Modifier.padding(top = spacing.screenMargin)) {
          SecondaryText(stringResource(shownFooter.text), MaterialTheme.typography.bodyMedium)
        }
        is PermissionPageFooter.DeniedNotice -> Box(Modifier.padding(top = spacing.firstRunMargin)) {
          DeniedNoticeCard(shownFooter)
        }
      }
    }
  }
}

private data class PermissionPageSpec(
  val shape: Shape,
  val tone: BadgeTone,
  val icon: DrawableResource,
  val title: StringResource,
  val body: StringResource,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeniedNoticeCard(notice: PermissionPageFooter.DeniedNotice) {
  val spacing = TabsTheme.spacing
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
      FirstLineIcon(notice.icon, TabsTheme.sizes.noticeIcon)
      Column(verticalArrangement = Arrangement.spacedBy(spacing.extraSmall)) {
        Text(
          text = stringResource(notice.title),
          style = MaterialTheme.typography.titleSmallEmphasized,
        )
        Text(
          text = stringResource(notice.body),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
  }
}
