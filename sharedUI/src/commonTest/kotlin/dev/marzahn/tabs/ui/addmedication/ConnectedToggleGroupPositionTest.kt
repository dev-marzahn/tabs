package dev.marzahn.tabs.ui.addmedication

import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectedToggleGroupPositionTest {

  @Test
  fun twoOptionGroupUsesLeadingAndTrailingPositions() {
    assertEquals(
      listOf(ToggleSegmentPosition.Leading, ToggleSegmentPosition.Trailing),
      List(2) { index -> toggleSegmentPosition(index, count = 2) },
    )
  }

  @Test
  fun threeOptionGroupUsesLeadingMiddleAndTrailingPositions() {
    assertEquals(
      listOf(
        ToggleSegmentPosition.Leading,
        ToggleSegmentPosition.Middle,
        ToggleSegmentPosition.Trailing,
      ),
      List(3) { index -> toggleSegmentPosition(index, count = 3) },
    )
  }
}
