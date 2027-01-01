package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

internal class LineWidths(private val measurer: TextMeasurer, private val density: Density) {
  fun of(text: String, style: TextStyle): Dp =
    with(density) { measurer.measure(text, style, softWrap = false).size.width.toDp() }

  fun widest(texts: List<String>, style: TextStyle): Dp = texts.maxOf { of(it, style) }
}

@Composable
internal fun rememberLineWidths(): LineWidths {
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  return remember(measurer, density) { LineWidths(measurer, density) }
}
