package dev.marzahn.tabs.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.marzahn.tabs.ui.common.defaultSpatialPixelSpec

internal class MovingItem(val key: String, val content: @Composable () -> Unit)

internal fun MutableList<MovingItem>.movingItem(key: String, content: @Composable () -> Unit) {
  add(MovingItem(key, content))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun LazyListScope.movingItems(items: List<MovingItem>) = items(items, key = { it.key }) { item ->
  val motion = MaterialTheme.motionScheme
  Column(
    Modifier.animateItem(
      fadeInSpec = motion.defaultEffectsSpec(),
      placementSpec = motion.defaultSpatialPixelSpec(),
      fadeOutSpec = motion.defaultEffectsSpec(),
    ),
  ) {
    item.content()
  }
}
