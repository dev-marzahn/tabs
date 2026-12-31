package dev.marzahn.tabs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ComposeMaterial3Flags
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
class TabsColors(
  val rowContainer: Color,
  val toggleContainer: Color,
)

private val LightTabsColors = TabsColors(
  rowContainer = TabsLightColorScheme.surfaceContainerLow,
  toggleContainer = TabsLightColorScheme.surfaceContainerHighest,
)

private val DarkTabsColors = TabsColors(
  rowContainer = TabsDarkColorScheme.surfaceContainer,
  toggleContainer = TabsDarkColorScheme.surfaceContainerHigh,
)

@Suppress("CompositionLocalAllowlist")
private val LocalTabsColors = staticCompositionLocalOf { LightTabsColors }
@Suppress("CompositionLocalAllowlist")
private val LocalTabsSpacing = staticCompositionLocalOf { DefaultTabsSpacing }
@Suppress("CompositionLocalAllowlist")
private val LocalTabsSizes = staticCompositionLocalOf { DefaultTabsSizes }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TabsTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  ComposeMaterial3Flags.isSnackbarStylingFixEnabled = true
  val colorScheme = if (darkTheme) TabsDarkColorScheme else TabsLightColorScheme
  val tabsColors = if (darkTheme) DarkTabsColors else LightTabsColors
  CompositionLocalProvider(
    LocalTabsColors provides tabsColors,
    LocalTabsSpacing provides DefaultTabsSpacing,
    LocalTabsSizes provides DefaultTabsSizes,
  ) {
    MaterialExpressiveTheme(
      colorScheme = colorScheme,
      motionScheme = MotionScheme.expressive(),
      shapes = TabsShapes,
      typography = TabsTypography,
      content = content,
    )
  }
}

object TabsTheme {
  val colors: TabsColors
    @Composable
    @ReadOnlyComposable
    get() = LocalTabsColors.current

  val spacing: TabsSpacing
    @Composable
    @ReadOnlyComposable
    get() = LocalTabsSpacing.current

  val sizes: TabsSizes
    @Composable
    @ReadOnlyComposable
    get() = LocalTabsSizes.current
}
