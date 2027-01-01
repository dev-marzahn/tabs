package dev.marzahn.tabs.ui.dose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.SecondaryText
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.WideTabsButton
import dev.marzahn.tabs.ui.common.countStringResource
import dev.marzahn.tabs.ui.common.defaultSpatialSizeTransform
import dev.marzahn.tabs.ui.common.screenContentPadding
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.dose_answer_go_to_today
import dev.marzahn.tabs.ui.resources.dose_answer_remaining_more
import dev.marzahn.tabs.ui.resources.dose_answer_remaining_one
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DoseAnswerBottomBar(
  content: DoseAnswerContentState,
  focus: DoseAnswerFocus,
  callbacks: DoseAnswerCallbacks,
  modifier: Modifier = Modifier,
) {
  if (content == DoseAnswerContentState.Loading) return
  val scheme = MaterialTheme.motionScheme
  AnimatedContent(
    targetState = content,
    modifier = modifier,
    transitionSpec = { scheme.replacingTheButtons() },
    contentAlignment = Alignment.BottomCenter,
    contentKey = { it is DoseAnswerContentState.Active },
  ) { shown ->
    BottomBarColumn {
      if (shown is DoseAnswerContentState.Active) {
        focus.AfterSnoozeGoesEffect(shown.isSnoozeOffered)
        DosesLeftToAnswer(shown.remainingCount)
        Spacer(modifier = Modifier.height(TabsTheme.spacing.medium))
        SnoozeAndTakeAll(shown.isSnoozeOffered, callbacks.onTakeAll, callbacks.onSnooze, focus)
      } else {
        WideTabsButton(
          stringResource(Res.string.dose_answer_go_to_today),
          callbacks.onNavigateToToday,
          TabsButtonStyle.Filled,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun MotionScheme.replacingTheButtons() = ContentTransform(
  targetContentEnter = fadeIn(defaultEffectsSpec()),
  initialContentExit = fadeOut(fastEffectsSpec()),
  sizeTransform = defaultSpatialSizeTransform(),
)

@Composable
private fun DosesLeftToAnswer(count: Int) = SecondaryText(
  countStringResource(
    count,
    one = Res.string.dose_answer_remaining_one,
    more = Res.string.dose_answer_remaining_more,
  ),
)

@Composable
private fun BottomBarColumn(content: @Composable ColumnScope.() -> Unit) = Box(
  contentAlignment = Alignment.TopCenter,
  modifier = Modifier
    .fillMaxWidth()
    .navigationBarsPadding()
    .padding(screenContentPadding(top = TabsTheme.spacing.medium, bottom = TabsTheme.spacing.large)),
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.widthIn(max = TabsTheme.sizes.maxContentWidth),
    content = content,
  )
}
