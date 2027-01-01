package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ripple
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role

internal sealed interface RowInteraction {
  val isEnabled: Boolean

  data object None : RowInteraction {
    override val isEnabled = true
  }

  data class Click(override val isEnabled: Boolean = true, val onClick: () -> Unit) : RowInteraction

  data class Toggle(
    val isOn: Boolean,
    override val isEnabled: Boolean,
    val onChange: (Boolean) -> Unit,
  ) : RowInteraction
}

internal fun Modifier.respondingTo(
  interaction: RowInteraction,
  presses: MutableInteractionSource,
  shape: Shape,
): Modifier {
  val ripple = ripple(focusRingShape = shape)
  val isEnabled = interaction.isEnabled
  return when (interaction) {
    RowInteraction.None -> this
    is RowInteraction.Click ->
      clickable(presses, ripple, isEnabled, role = Role.Button, onClick = interaction.onClick)
    is RowInteraction.Toggle ->
      toggleable(interaction.isOn, presses, ripple, isEnabled, Role.Switch, interaction.onChange)
  }
}
