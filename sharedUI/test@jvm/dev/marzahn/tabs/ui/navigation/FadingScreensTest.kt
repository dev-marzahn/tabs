package dev.marzahn.tabs.ui.navigation

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class FadingScreensTest {
  @Test
  fun theOldScreenFadesEvenlyWhileAScreenOpens() = runWithScreens {
    open("Blank")
    advance(EARLY_IN_A_CHANGE_MILLIS)

    assertFadingEvenly("First")
  }

  @Test
  fun theOldScreenFadesEvenlyWhileItCloses() = runWithScreens {
    openWithoutWatching("Blank")
    openWithoutWatching("Second")

    goBack()
    advance(EARLY_IN_A_CHANGE_MILLIS)

    assertFadingEvenly("Second")
  }

  private fun ScreensUnderTest.assertFadingEvenly(name: String) {
    val pixels = onRoot().captureToImage().toPixelMap()
    val left = ceil(leftOf(name)).toInt().coerceAtLeast(0)
    val right = floor(rightOf(name)).toInt().coerceAtMost(pixels.width)
    val belowTheText = pixels.height * 3 / 4
    val colours = (left until right).map { x -> pixels[x, belowTheText] }.distinct()

    assertEquals(1, colours.size, "$name fades unevenly: $colours")
    assertNotEquals(colourOf(name), colours.single())
  }

  private companion object {
    const val EARLY_IN_A_CHANGE_MILLIS = 4 * FRAME_MILLIS
  }
}
