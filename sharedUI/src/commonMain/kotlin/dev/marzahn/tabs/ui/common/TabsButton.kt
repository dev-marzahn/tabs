package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

internal enum class TabsButtonStyle { Filled, Tonal, Outlined, Text, TextInContentColor }

internal enum class TabsButtonSize {
  Small,
  Medium,
  ;

  val height: Dp
    @Composable
    @ReadOnlyComposable
    get() = when (this) {
      Small -> TabsTheme.sizes.inlineButtonHeight
      Medium -> TabsTheme.sizes.mainButtonHeight
    }
}

@Suppress("LongParameterList")
@Composable
internal fun TabsButton(
  label: String,
  onClick: () -> Unit,
  style: TabsButtonStyle,
  modifier: Modifier = Modifier,
  size: TabsButtonSize = TabsButtonSize.Small,
  icon: DrawableResource? = null,
  enabled: Boolean = true,
  interactionSource: MutableInteractionSource? = null,
) {
  TabsButton(style, onClick, modifier, size, enabled, interactionSource) {
    if (icon != null) TabsButtonIcon(icon, size)
    Text(label)
  }
}

@Composable
internal fun WideTabsButton(
  label: String,
  onClick: () -> Unit,
  style: TabsButtonStyle,
  size: TabsButtonSize = TabsButtonSize.Medium,
) = TabsButton(label, onClick, style, Modifier.fillMaxWidth(), size)

@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TabsButton(
  style: TabsButtonStyle,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: TabsButtonSize = TabsButtonSize.Small,
  enabled: Boolean = true,
  interactionSource: MutableInteractionSource? = null,
  content: @Composable RowScope.() -> Unit,
) {
  val height = size.height
  Button(
    onClick = onClick,
    shapes = ButtonDefaults.shapesFor(height),
    modifier = modifier.heightIn(min = height),
    enabled = enabled,
    colors = style.colors(),
    elevation = null,
    border = if (style == TabsButtonStyle.Outlined) outline(enabled) else null,
    contentPadding = when (style) {
      TabsButtonStyle.Text, TabsButtonStyle.TextInContentColor -> ButtonDefaults.TextButtonContentPadding
      else -> ButtonDefaults.contentPaddingFor(height)
    },
    interactionSource = interactionSource,
  ) {
    ProvideTextStyle(ButtonDefaults.textStyleFor(height).copy(textAlign = TextAlign.Center)) { content() }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TabsButtonIcon(icon: DrawableResource, size: TabsButtonSize = TabsButtonSize.Small) {
  val height = size.height
  Icon(
    painterResource(icon),
    contentDescription = null,
    Modifier.padding(end = ButtonDefaults.iconSpacingFor(height)).size(ButtonDefaults.iconSizeFor(height)),
  )
}

@Composable
private fun TabsButtonStyle.colors(): ButtonColors = with(MaterialTheme.colorScheme) {
  when (this@colors) {
    TabsButtonStyle.Filled -> ButtonDefaults.buttonColors()
    TabsButtonStyle.Tonal -> ButtonDefaults.filledTonalButtonColors(primaryContainer, onPrimaryContainer)
    TabsButtonStyle.Outlined -> ButtonDefaults.outlinedButtonColors(contentColor = onSurface)
    TabsButtonStyle.Text -> ButtonDefaults.textButtonColors()
    TabsButtonStyle.TextInContentColor -> ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
  }
}

@Composable
private fun outline(enabled: Boolean): BorderStroke {
  val border = ButtonDefaults.outlinedButtonBorder(enabled)
  return if (enabled) BorderStroke(border.width, MaterialTheme.colorScheme.outlineVariant) else border
}
