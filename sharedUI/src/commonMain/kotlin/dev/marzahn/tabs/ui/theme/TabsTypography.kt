package dev.marzahn.tabs.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.marzahn.tabs.ui.common.TABULAR_FIGURES

private val SystemFontWithMediumOnAndroid8: FontFamily = FontFamily.SansSerif

internal fun TextStyle.tabularFigures(): TextStyle = copy(fontFeatureSettings = TABULAR_FIGURES)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val TabsTypography: Typography = Typography(
  displaySmall = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 36.sp,
    lineHeight = 44.sp,
  ),
  displaySmallEmphasized = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.SemiBold,
    fontSize = 36.sp,
    lineHeight = 44.sp,
  ),
  headlineLarge = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 32.sp,
    lineHeight = 40.sp,
  ),
  headlineLargeEmphasized = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.SemiBold,
    fontSize = 32.sp,
    lineHeight = 40.sp,
  ),
  headlineMedium = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 28.sp,
    lineHeight = 36.sp,
  ),
  headlineMediumEmphasized = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.SemiBold,
    fontSize = 28.sp,
    lineHeight = 36.sp,
  ),
  headlineSmall = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 24.sp,
    lineHeight = 32.sp,
  ),
  headlineSmallEmphasized = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.SemiBold,
    fontSize = 24.sp,
    lineHeight = 32.sp,
  ),
  titleLarge = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 22.sp,
    lineHeight = 28.sp,
  ),
  titleLargeEmphasized = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
  ),
  titleMediumEmphasized = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 24.sp,
  ),
  titleSmall = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  titleSmallEmphasized = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  bodySmall = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
  ),
  labelMedium = TextStyle(
    fontFamily = SystemFontWithMediumOnAndroid8,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
  ),
)
