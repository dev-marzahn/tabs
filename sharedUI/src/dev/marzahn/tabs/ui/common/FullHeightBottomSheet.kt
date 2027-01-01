package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@ExperimentalMaterial3Api
@Composable
internal fun FullHeightBottomSheet(
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberFullHeightSheetState(),
  sheetContent: @Composable ColumnScope.() -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = MaterialTheme.shapes.extraLarge.copy(
      bottomStart = ZeroCornerSize,
      bottomEnd = ZeroCornerSize,
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier,
    content = sheetContent,
  )
}

@ExperimentalMaterial3Api
@Composable
internal fun rememberFullHeightSheetState(): SheetState = rememberBottomSheetState(
  initialValue = SheetValue.Hidden,
  enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
)
