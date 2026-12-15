package dev.marzahn.tabs.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

@Suppress("CompositionLocalAllowlist")
private val LocalTabsSpacing = staticCompositionLocalOf { DefaultTabsSpacing }
@Suppress("CompositionLocalAllowlist")
private val LocalTabsSizes = staticCompositionLocalOf { DefaultTabsSizes }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TabsTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) TabsDarkColorScheme else TabsLightColorScheme
  CompositionLocalProvider(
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
  val spacing: TabsSpacing
    @Composable
    @ReadOnlyComposable
    get() = LocalTabsSpacing.current

  val sizes: TabsSizes
    @Composable
    @ReadOnlyComposable
    get() = LocalTabsSizes.current
}
