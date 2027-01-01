package dev.marzahn.tabs.ui.lock

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

private val noReader = flowOf(ReaderFocus.NotOnScreen)

@Composable
internal actual fun rememberReaderFocus(): Flow<ReaderFocus> = noReader
