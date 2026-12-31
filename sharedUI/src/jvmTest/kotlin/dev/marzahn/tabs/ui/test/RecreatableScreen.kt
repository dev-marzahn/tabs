package dev.marzahn.tabs.ui.test

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.LocalRetainedValuesStoreProvider
import androidx.compose.runtime.retain.retainManagedRetainedValuesStore
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi

@OptIn(ExperimentalTestApi::class)
internal class RecreatableScreen {
  private var isCreated by mutableStateOf(true)

  @Composable
  fun Provide(content: @Composable () -> Unit) {
    val retainedWhileAway = retainManagedRetainedValuesStore()
    if (isCreated) LocalRetainedValuesStoreProvider(retainedWhileAway, content)
  }

  fun recreate(test: ComposeUiTest) {
    isCreated = false
    test.waitForIdle()
    isCreated = true
    test.waitForIdle()
  }
}
