package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PinnedBarScaffold(
  snackbarHostState: SnackbarHostState,
  topBar: @Composable (TopAppBarScrollBehavior) -> Unit,
  modifier: Modifier = Modifier,
  bottomBar: @Composable () -> Unit = {},
  contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
  scrollBehavior: TopAppBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
  content: @Composable (PaddingValues) -> Unit,
) {
  Scaffold(
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = { topBar(scrollBehavior) },
    bottomBar = bottomBar,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    contentWindowInsets = contentWindowInsets,
    content = content,
  )
}
