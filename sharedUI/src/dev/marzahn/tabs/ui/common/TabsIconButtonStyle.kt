package dev.marzahn.tabs.ui.common

import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

internal enum class TabsIconButtonStyle {
  Tonal,
  Plain,
  ;

  val colors: IconButtonColors
    @Composable
    get() = with(MaterialTheme.colorScheme) {
      when (this@TabsIconButtonStyle) {
        Tonal -> IconButtonDefaults.filledTonalIconButtonColors(surfaceContainerHighest, onSurfaceVariant)
        Plain -> IconButtonDefaults.iconButtonColors(contentColor = onSurfaceVariant)
      }
    }
}
