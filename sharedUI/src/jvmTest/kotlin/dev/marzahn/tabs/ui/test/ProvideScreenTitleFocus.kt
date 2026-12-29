package dev.marzahn.tabs.ui.test

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module

@Composable
internal fun ProvideScreenTitleFocus(content: @Composable () -> Unit) {
  val koin = remember { koinApplication { modules(module { single { ScreenTitleFocus() } }) } }
  KoinIsolatedContext(koin, content)
}
