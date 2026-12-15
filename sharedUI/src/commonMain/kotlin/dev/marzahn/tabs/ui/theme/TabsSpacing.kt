package dev.marzahn.tabs.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
class TabsSpacing(
  val hairline: Dp,
  val extraSmall: Dp,
  val small: Dp,
  val medium: Dp,
  val large: Dp,
  val extraLarge: Dp,
  val extraExtraLarge: Dp,
  val section: Dp,
  val pageTop: Dp,
) {
  val screenMargin: Dp get() = large
  val firstRunMargin: Dp get() = extraExtraLarge
}

internal val DefaultTabsSpacing = TabsSpacing(
  hairline = 2.dp,
  extraSmall = 4.dp,
  small = 8.dp,
  medium = 12.dp,
  large = 16.dp,
  extraLarge = 20.dp,
  extraExtraLarge = 24.dp,
  section = 28.dp,
  pageTop = 40.dp,
)
