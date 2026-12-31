package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_back_content_description
import dev.marzahn.tabs.ui.resources.ic_dose_back
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScreenTopBar(
  title: StringResource,
  onBack: () -> Unit,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  backLabel: StringResource = Res.string.common_back_content_description,
  actions: @Composable RowScope.() -> Unit = {},
) {
  TopAppBar(
    title = { ScreenTitle(stringResource(title), maxLines = 1) },
    navigationIcon = {
      IconButton(onClick = onBack) {
        Icon(
          painter = painterResource(Res.drawable.ic_dose_back),
          contentDescription = stringResource(backLabel),
        )
      }
    },
    actions = actions,
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
      titleContentColor = MaterialTheme.colorScheme.onSurface,
      navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
      actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    scrollBehavior = scrollBehavior,
  )
}

@Composable
internal fun TopBarAction(icon: DrawableResource, labelRes: StringResource, onClick: () -> Unit) =
  TooltipIconButton(icon, stringResource(labelRes), onClick)
