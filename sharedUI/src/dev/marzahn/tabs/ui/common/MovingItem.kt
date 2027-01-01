package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex

internal class MovingItem(val key: String, val zIndex: Float, val content: @Composable () -> Unit)

internal fun MutableList<MovingItem>.movingItem(
  key: String,
  zIndex: Float = 0f,
  content: @Composable () -> Unit,
) {
  add(MovingItem(key, zIndex, content))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun LazyListScope.movingItems(items: List<MovingItem>) = items(items, key = { it.key }) { item ->
  val motion = MaterialTheme.motionScheme
  Column(
    Modifier.zIndex(item.zIndex).animateItem(
      fadeInSpec = motion.defaultEffectsSpec(),
      placementSpec = motion.defaultSpatialPixelSpec(),
      fadeOutSpec = motion.defaultEffectsSpec(),
    ),
  ) {
    item.content()
  }
}

internal val LazyListState.isAtTop: Boolean
  get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0
