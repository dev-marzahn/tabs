package dev.marzahn.tabs.ui.dose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.ScreenReader
import dev.marzahn.tabs.ui.common.ScreenTitle
import dev.marzahn.tabs.ui.common.SecondaryText
import dev.marzahn.tabs.ui.common.TabsIconButton
import dev.marzahn.tabs.ui.common.TabsIconButtonStyle
import dev.marzahn.tabs.ui.common.showsRow
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_back
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.stringResource

private val isTopBarSmall: Boolean
  @Composable
  @ReadOnlyComposable
  get() = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun doseAnswerScrollBehavior(): TopAppBarScrollBehavior =
  if (isTopBarSmall) {
    TopAppBarDefaults.pinnedScrollBehavior()
  } else {
    TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ForgetListOffsetOnceLeftEffect(content: DoseAnswerContentState, topBar: TopAppBarState) {
  var isOffsetOfList by rememberSaveable { mutableStateOf(false) }
  SideEffect(content) {
    when (content) {
      is DoseAnswerContentState.Loading -> Unit
      is DoseAnswerContentState.Active -> isOffsetOfList = true
      is DoseAnswerContentState.Message -> if (isOffsetOfList) {
        topBar.contentOffset = 0f
        isOffsetOfList = false
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DoseAnswerTopBar(
  title: String,
  date: String,
  scrollBehavior: TopAppBarScrollBehavior,
  screenReader: ScreenReader,
  onBack: () -> Unit,
) {
  if (isTopBarSmall) {
    SmallTopBar(title, date, isContentBeneath = scrollBehavior.state.contentOffset < 0f, screenReader, onBack)
  } else {
    CollapsingTopBar(title, date, onBack, scrollBehavior, screenReader)
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollapsingTopBar(
  title: String,
  date: String,
  onBack: () -> Unit,
  scrollBehavior: TopAppBarScrollBehavior,
  screenReader: ScreenReader,
) {
  val typography = MaterialTheme.typography
  TwoRowsTopAppBar(
    title = { isExpanded ->
      ScreenTitle(
        text = title,
        style = (if (isExpanded) typography.headlineMediumEmphasized else typography.titleLargeEmphasized)
          .tabularFigures(),
        screenReader = screenReader,
        isInView = { scrollBehavior.showsRow(isExpanded) },
      )
    },
    subtitle = { isExpanded ->
      Text(
        text = date,
        style = typography.bodyLarge,
        modifier = Modifier.paddingFromBaseline(bottom = if (isExpanded) TabsTheme.spacing.section else Dp.Unspecified),
      )
    },
    navigationIcon = { BackButton(onBack) },
    collapsedHeight = maxOf(
      TopAppBarDefaults.MediumAppBarCollapsedHeight,
      oneLineOfEach(typography.titleLargeEmphasized, typography.bodyLarge),
    ),
    expandedHeight = TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    scrollBehavior = scrollBehavior,
  )
}

@Composable
@ReadOnlyComposable
private fun oneLineOfEach(title: TextStyle, date: TextStyle): Dp =
  with(LocalDensity.current) { title.lineHeight.toDp() + date.lineHeight.toDp() }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SmallTopBar(
  title: String,
  date: String,
  isContentBeneath: Boolean,
  screenReader: ScreenReader,
  onBack: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val spacing = TabsTheme.spacing
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall),
    modifier = Modifier
      .fillMaxWidth()
      .background(if (isContentBeneath) colors.surfaceContainer else colors.surface)
      .windowInsetsPadding(TopAppBarDefaults.windowInsets)
      .heightIn(min = TopAppBarDefaults.TopAppBarExpandedHeight)
      .padding(start = spacing.extraSmall, end = spacing.large, top = spacing.small, bottom = spacing.small),
  ) {
    BackButton(onBack)
    Column {
      ScreenTitle(title, MaterialTheme.typography.titleLargeEmphasized.tabularFigures(), screenReader = screenReader)
      SecondaryText(date)
    }
  }
}

@Composable
private fun BackButton(onBack: () -> Unit) = TabsIconButton(
  icon = Res.drawable.ic_dose_back,
  label = stringResource(Res.string.dose_answer_back),
  onClick = onBack,
  style = TabsIconButtonStyle.Tonal,
)
