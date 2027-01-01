package dev.marzahn.tabs.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Suppress("LongParameterList")
@Immutable
class TabsSizes(
  val pageDotHeight: Dp,
  val pageDotActiveWidth: Dp,
  val noticeIcon: Dp,
  val heroIcon: Dp,
  val minTouchTarget: Dp,
  val mainButtonHeight: Dp,
  val inlineButtonHeight: Dp,
  val heroBadge: Dp,
  val maxContentWidth: Dp,
  val statusIcon: Dp,
  val statusGlyph: Dp,
  val buttonLoadingIndicator: Dp,
  val rowMinHeight: Dp,
  val skippedStrokeWidth: Dp,
  val fabBottomClearance: Dp,
  val emptyBodyMaxWidth: Dp,
  val emptyNoticesGap: Dp,
  val emptyRestoreGap: Dp,
)

internal val DefaultTabsSizes = TabsSizes(
  pageDotHeight = 8.dp,
  pageDotActiveWidth = 24.dp,
  noticeIcon = 20.dp,
  heroIcon = 48.dp,
  minTouchTarget = 48.dp,
  mainButtonHeight = 56.dp,
  inlineButtonHeight = 40.dp,
  heroBadge = 112.dp,
  maxContentWidth = 600.dp,
  statusIcon = 40.dp,
  statusGlyph = 20.dp,
  buttonLoadingIndicator = 24.dp,
  rowMinHeight = 72.dp,
  skippedStrokeWidth = 1.5.dp,
  fabBottomClearance = 96.dp,
  emptyBodyMaxWidth = 280.dp,
  emptyNoticesGap = 32.dp,
  emptyRestoreGap = 36.dp,
)
