package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_check
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SheetTakeButton(
  label: StringResource,
  enabled: Boolean,
  onTake: () -> Unit,
  modifier: Modifier = Modifier,
) = TabsButton(
  label = stringResource(label),
  onClick = onTake,
  style = TabsButtonStyle.Filled,
  modifier = modifier,
  size = TabsButtonSize.Medium,
  icon = Res.drawable.ic_home_check,
  enabled = enabled,
)
