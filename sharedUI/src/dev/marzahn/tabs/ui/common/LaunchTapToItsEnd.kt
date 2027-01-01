package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.database.ScreenWrites
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun CoroutineScope.launchTapToItsEnd(screenWrites: ScreenWrites, action: suspend () -> Unit) {
  launch(screenWrites.basedOnScreen()) { withContext(NonCancellable) { action() } }
}
