package dev.marzahn.tabs.ui.lock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.marzahn.tabs.ui.common.BottomActionBar
import dev.marzahn.tabs.ui.common.HeroBadge
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_addmed_lock
import dev.marzahn.tabs.ui.resources.lock_prompt_title
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun LockScreen(
  backStack: List<NavKey>,
  focusAfterLanding: FocusAfterLanding,
  viewModel: LockViewModel = koinViewModel(),
) {
  val message by viewModel.message.collectAsStateWithLifecycle()
  val promptTitle = stringResource(Res.string.lock_prompt_title)
  val buttonFocus = remember { FocusRequester() }
  val lifecycle = LocalLifecycleOwner.current.lifecycle

  LaunchedEffect(lifecycle, viewModel, backStack, promptTitle) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
      viewModel.askWhenDue(snapshotFlow { backStack.toList() }, promptTitle)
    }
  }
  LaunchedEffect(lifecycle, viewModel, focusAfterLanding, buttonFocus) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
      viewModel.closedPrompts.collectLatest { closed ->
        val whatHappened = "${getString(closed.title)}. ${getString(closed.text)}"
        focusAfterLanding.moveThenSay(whatHappened) { buttonFocus.requestFocus() }
      }
    }
  }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = rememberLeaveTabs(),
  )
  Scaffold(
    bottomBar = {
      BottomActionBar(
        label = stringResource(message.button),
        enabled = true,
        isWorking = false,
        onPress = { viewModel.askAgain(promptTitle) },
        modifier = Modifier
          .focusRequester(buttonFocus)
          .focusProperties { if (focusAfterLanding.isReaderExploring) canFocus = !focusAfterLanding.isLanding },
      )
    },
  ) { innerPadding -> LockExplanation(message, Modifier.padding(innerPadding)) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LockExplanation(message: LockMessage, modifier: Modifier = Modifier) {
  val spacing = TabsTheme.spacing
  val margin = spacing.extraExtraLarge
  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(start = margin, top = spacing.pageTop * 2, end = margin, bottom = margin),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    with(MaterialTheme.colorScheme) {
      HeroBadge(
        Res.drawable.ic_addmed_lock,
        MaterialShapes.Cookie4Sided.toShape(),
        primaryContainer,
        onPrimaryContainer,
      )
    }
    Spacer(modifier = Modifier.height(margin))
    Text(
      stringResource(message.title),
      textAlign = TextAlign.Center,
      style = MaterialTheme.typography.headlineSmall,
      modifier = Modifier.semantics { heading() },
    )
    Spacer(modifier = Modifier.height(spacing.small))
    Text(
      stringResource(message.text),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.widthIn(max = TabsTheme.sizes.maxContentWidth),
    )
  }
}
