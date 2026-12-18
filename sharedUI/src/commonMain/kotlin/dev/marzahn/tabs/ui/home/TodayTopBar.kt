package dev.marzahn.tabs.ui.home

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.common.formatFullDate
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_history
import dev.marzahn.tabs.ui.resources.home_action_medications
import dev.marzahn.tabs.ui.resources.home_title
import dev.marzahn.tabs.ui.resources.ic_home_history
import dev.marzahn.tabs.ui.resources.ic_medication
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TodayTopBar(
  today: LocalDate,
  scrollBehavior: TopAppBarScrollBehavior,
  onOpenHistory: () -> Unit,
  onOpenMedications: () -> Unit,
) {
  LargeFlexibleTopAppBar(
    title = {
      Text(
        text = stringResource(Res.string.home_title),
        style = MaterialTheme.typography.headlineLargeEmphasized,
      )
    },
    subtitle = {
      Text(
        text = formatFullDate(today),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    actions = {
      TodayTopBarAction(
        icon = Res.drawable.ic_home_history,
        labelRes = Res.string.home_action_history,
        onClick = onOpenHistory,
      )
      TodayTopBarAction(
        icon = Res.drawable.ic_medication,
        labelRes = Res.string.home_action_medications,
        onClick = onOpenMedications,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayTopBarAction(
  icon: DrawableResource,
  labelRes: StringResource,
  onClick: () -> Unit,
) {
  val label = stringResource(labelRes)
  TooltipBox(
    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
    tooltip = { PlainTooltip { Text(label) } },
    state = rememberTooltipState(),
  ) {
    IconButton(onClick = onClick) {
      Icon(painter = painterResource(icon), contentDescription = label)
    }
  }
}
