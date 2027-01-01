package dev.marzahn.tabs.ui.common

import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun MotionScheme.defaultSpatialPixelSpec(): FiniteAnimationSpec<IntOffset> =
  defaultSpatialSpec<IntOffset>().endingWithin(IntOffset.VisibilityThreshold)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun MotionScheme.defaultSpatialSizeSpec(): FiniteAnimationSpec<IntSize> =
  defaultSpatialSpec<IntSize>().endingWithin(IntSize.VisibilityThreshold)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun MotionScheme.defaultSpatialSizeTransform(): SizeTransform =
  SizeTransform(clip = false) { _, _ -> defaultSpatialSizeSpec() }

internal fun <T> FiniteAnimationSpec<T>.endingWithin(threshold: T): FiniteAnimationSpec<T> =
  if (this is SpringSpec) spring(dampingRatio, stiffness, threshold) else this
