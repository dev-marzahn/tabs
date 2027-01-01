package dev.marzahn.tabs.ui.common

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior

private const val HALF_COLLAPSED = 0.5f

@OptIn(ExperimentalMaterial3Api::class)
internal fun TopAppBarScrollBehavior.showsRow(isExpanded: Boolean): Boolean =
  isExpanded == state.collapsedFraction < HALF_COLLAPSED
