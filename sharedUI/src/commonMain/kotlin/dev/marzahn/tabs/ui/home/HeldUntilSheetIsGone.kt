package dev.marzahn.tabs.ui.home

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun heldUntilSheetIsGone(latest: HomeUiState.Content, sheetState: SheetState): HomeUiState.Content {
  var lastWithSheet by remember { mutableStateOf<HomeUiState.Content?>(null) }
  val isSheetOpen = latest.doseSheet != null
  if (isSheetOpen) {
    SideEffect { lastWithSheet = latest }
    return latest
  }
  LaunchedEffect(sheetState) {
    try {
      if (lastWithSheet != null) sheetState.hide()
    } finally {
      lastWithSheet = null
    }
  }
  return lastWithSheet ?: latest
}
