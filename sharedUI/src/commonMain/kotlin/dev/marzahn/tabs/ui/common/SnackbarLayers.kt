package dev.marzahn.tabs.ui.common

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable

internal class SnackbarLayers(
  val front: SnackbarHostState = SnackbarHostState(),
  val behind: SnackbarHostState = SnackbarHostState(),
)

internal fun SnackbarHostState.asOnlyLayer() = SnackbarLayers(front = this, behind = this)

@Composable
internal fun TabsSnackbarHost(layers: SnackbarLayers) =
  TabsSnackbarHost(if (layers.front.currentSnackbarData != null) layers.front else layers.behind)
