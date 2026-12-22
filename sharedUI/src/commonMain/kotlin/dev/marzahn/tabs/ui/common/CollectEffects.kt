package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

@Composable
internal fun <T> CollectEffects(effects: Flow<T>, onEffect: CoroutineScope.(T) -> Unit) {
  val currentOnEffect by rememberUpdatedState(onEffect)
  LaunchedEffect(effects) {
    effects.collect { effect -> currentOnEffect(effect) }
  }
}
