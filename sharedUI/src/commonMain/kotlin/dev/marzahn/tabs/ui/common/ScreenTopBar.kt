package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.common_back_content_description
import dev.marzahn.tabs.ui.resources.ic_dose_back
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ScreenTopBar(
  title: StringResource,
  onBack: () -> Unit,
  scrollBehavior: TopAppBarScrollBehavior,
  backLabel: StringResource = Res.string.common_back_content_description,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val typography = MaterialTheme.typography
  val titleText = stringResource(title)
  val backButton = @Composable {
    TabsIconButton(Res.drawable.ic_dose_back, stringResource(backLabel), onBack, TabsIconButtonStyle.Tonal)
  }
  if (isTopBarSmall) {
    TopAppBar(
      title = { ScreenTitle(titleText, typography.titleLargeEmphasized, maxLines = 1) },
      navigationIcon = backButton,
      actions = actions,
      scrollBehavior = scrollBehavior,
    )
  } else {
    TwoRowsTopAppBar(
      title = { isExpanded ->
        Box(Modifier.padding(bottom = if (isExpanded) TabsTheme.spacing.medium else 0.dp)) {
          ScreenTitle(
            text = titleText,
            style = if (isExpanded) typography.headlineMediumEmphasized else typography.titleLargeEmphasized,
            maxLines = 1,
            isInView = { scrollBehavior.showsRow(isExpanded) },
          )
        }
      },
      navigationIcon = backButton,
      actions = actions,
      expandedHeight = TopAppBarDefaults.MediumFlexibleAppBarWithoutSubtitleExpandedHeight,
      scrollBehavior = scrollBehavior,
    )
  }
}

@Composable
internal fun TopBarAction(icon: DrawableResource, labelRes: StringResource, onClick: () -> Unit) =
  TooltipIconButton(icon, stringResource(labelRes), onClick, TabsIconButtonStyle.Tonal)
