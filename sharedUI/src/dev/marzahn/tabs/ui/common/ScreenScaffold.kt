package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.StringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScreenScaffold(
  title: StringResource,
  onBack: () -> Unit,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier = Modifier,
  actions: @Composable RowScope.() -> Unit = {},
  content: @Composable (PaddingValues) -> Unit,
) = PinnedBarScaffold(
  snackbarHostState = snackbarHostState,
  topBar = { ScreenTopBar(title, onBack, it, actions = actions) },
  modifier = modifier,
  contentWindowInsets = WindowInsets.safeDrawing,
  scrollBehavior = collapsingUnlessSmallScrollBehavior(),
  content = content,
)
