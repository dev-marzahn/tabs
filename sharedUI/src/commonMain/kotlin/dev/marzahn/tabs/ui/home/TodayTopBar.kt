package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.common.ScreenTitle
import dev.marzahn.tabs.ui.common.TopBarAction
import dev.marzahn.tabs.ui.common.formatFullDate
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_history
import dev.marzahn.tabs.ui.resources.home_action_medications
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.home_title
import dev.marzahn.tabs.ui.resources.ic_home_history
import dev.marzahn.tabs.ui.resources.ic_medication
import dev.marzahn.tabs.ui.resources.ic_settings_gear
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

private const val HALF_COLLAPSED = 0.5f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TodayTopBar(
  today: LocalDate,
  scrollBehavior: TopAppBarScrollBehavior,
  navigation: TodayTopBarNavigation,
) {
  TwoRowsTopAppBar(
    expandedHeight = TopAppBarDefaults.LargeFlexibleAppBarWithSubtitleExpandedHeight,
    title = { isExpandedTitle ->
      ScreenTitle(
        text = stringResource(Res.string.home_title),
        style = MaterialTheme.typography.headlineLargeEmphasized,
        isInView = { isExpandedTitle == scrollBehavior.state.collapsedFraction < HALF_COLLAPSED },
      )
    },
    subtitle = { isExpandedSubtitle ->
      Text(
        text = formatFullDate(today),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.paddingFromBaseline(
          bottom = if (isExpandedSubtitle) TabsTheme.spacing.section else Dp.Unspecified,
        ),
      )
    },
    actions = {
      TopBarAction(
        icon = Res.drawable.ic_home_history,
        labelRes = Res.string.home_action_history,
        onClick = navigation.onOpenHistory,
      )
      TopBarAction(
        icon = Res.drawable.ic_medication,
        labelRes = Res.string.home_action_medications,
        onClick = navigation.onOpenMedications,
      )
      TopBarAction(
        icon = Res.drawable.ic_settings_gear,
        labelRes = Res.string.home_action_settings,
        onClick = navigation.onOpenSettings,
      )
    },
    scrollBehavior = scrollBehavior,
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = MaterialTheme.colorScheme.surface,
      scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
      titleContentColor = MaterialTheme.colorScheme.onSurface,
      subtitleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
  )
}
