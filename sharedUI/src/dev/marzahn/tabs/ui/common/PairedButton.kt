package dev.marzahn.tabs.ui.common

import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.DrawableResource

internal class PairedButton(
  val label: String,
  val style: TabsButtonStyle,
  val onClick: () -> Unit,
  val icon: DrawableResource? = null,
  val enabled: Boolean = true,
  val modifier: Modifier = Modifier,
)
