package dev.marzahn.tabs.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity

private const val HALF_COLLAPSED = 0.5f
private const val LEAST_OVERLAP = 0.01f

internal val isTopBarSmall: Boolean
  @Composable
  @ReadOnlyComposable
  get() = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun collapsingUnlessSmallScrollBehavior(): TopAppBarScrollBehavior =
  if (isTopBarSmall) {
    TopAppBarDefaults.pinnedScrollBehavior()
  } else {
    TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  }

@OptIn(ExperimentalMaterial3Api::class)
internal fun TopAppBarScrollBehavior.showsRow(isExpanded: Boolean): Boolean =
  isExpanded == state.collapsedFraction < HALF_COLLAPSED

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TopAppBarScrollBehavior.barColor(): State<Color> {
  val atTop = MaterialTheme.colorScheme.surface
  val scrolled = MaterialTheme.colorScheme.surfaceContainer
  if (isPinned) {
    val isContentBeneath by remember(state) { derivedStateOf { state.overlappedFraction > LEAST_OVERLAP } }
    return animateColorAsState(
      if (isContentBeneath) scrolled else atTop,
      MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
  }
  return remember(state, atTop, scrolled) {
    derivedStateOf { lerp(atTop, scrolled, FastOutLinearInEasing.transform(state.collapsedFraction)) }
  }
}
