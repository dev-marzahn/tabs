package dev.marzahn.tabs.ui.lock

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow

internal enum class ReaderFocus { NotOnScreen, OnAnotherItem, OnFocusedItem }

@Composable
internal expect fun rememberReaderFocus(): Flow<ReaderFocus>
