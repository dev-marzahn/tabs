package dev.marzahn.tabs.ui.common

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

internal enum class BadgeTone(val containerColor: (ColorScheme) -> Color, val contentColor: (ColorScheme) -> Color) {
  Primary(ColorScheme::primaryContainer, ColorScheme::onPrimaryContainer),
  Secondary(ColorScheme::secondaryContainer, ColorScheme::onSecondaryContainer),
  Tertiary(ColorScheme::tertiaryContainer, ColorScheme::onTertiaryContainer),
  Neutral(ColorScheme::surfaceContainerHighest, ColorScheme::onSurfaceVariant),
}
