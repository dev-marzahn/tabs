package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_check
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SheetIntro(
  text: StringResource,
  style: TextStyle = MaterialTheme.typography.bodyLarge,
  color: Color = MaterialTheme.colorScheme.onSurface,
) = Text(stringResource(text), Modifier.padding(bottom = TabsTheme.spacing.large), color, style = style)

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
