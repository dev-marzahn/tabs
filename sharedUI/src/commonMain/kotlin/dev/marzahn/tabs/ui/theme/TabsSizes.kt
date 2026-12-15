package dev.marzahn.tabs.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
class TabsSizes(
  val pageDotHeight: Dp,
  val pageDotActiveWidth: Dp,
  val noticeIcon: Dp,
  val heroIcon: Dp,
  val minTouchTarget: Dp,
  val mainButtonHeight: Dp,
  val heroBadge: Dp,
  val maxContentWidth: Dp,
)

internal val DefaultTabsSizes = TabsSizes(
  pageDotHeight = 8.dp,
  pageDotActiveWidth = 24.dp,
  noticeIcon = 20.dp,
  heroIcon = 48.dp,
  minTouchTarget = 48.dp,
  mainButtonHeight = 56.dp,
  heroBadge = 112.dp,
  maxContentWidth = 600.dp,
)
