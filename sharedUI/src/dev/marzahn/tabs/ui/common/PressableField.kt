package dev.marzahn.tabs.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_clock
import dev.marzahn.tabs.ui.theme.tabularFigures

private val PressKeys = setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.Spacebar)

@Composable
internal fun PressableField(
  label: String,
  value: String,
  support: FieldSupport?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  textStyle: TextStyle = LocalTextStyle.current,
  trailingIcon: (@Composable () -> Unit)? = null,
  maxLines: Int = 1,
  isError: Boolean = support?.isError == true,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val currentOnClick by rememberUpdatedState(onClick)
  LaunchedEffect(interactionSource) {
    interactionSource.interactions.collect { interaction ->
      if (interaction is PressInteraction.Release) {
        currentOnClick()
      }
    }
  }
  ReadOnlyField(
    value = value,
    label = label,
    trailingIcon = trailingIcon,
    isError = isError,
    supportingText = support?.text,
    textStyle = textStyle,
    interactionSource = interactionSource,
    maxLines = maxLines,
    modifier = modifier.onKeyEvent { event ->
      val isPress = event.type == KeyEventType.KeyDown && event.key in PressKeys
      if (isPress) currentOnClick()
      isPress
    }.semantics {
      role = Role.Button
      onClick {
        currentOnClick()
        true
      }
    },
  )
}

@Composable
internal fun TimeField(
  label: String,
  time: String,
  support: FieldSupport?,
  focus: FieldFocus,
  onClick: () -> Unit,
  widthWithoutIcon: Dp = fieldWidthAround(rememberLineWidths().of(time, timeFieldStyle())),
) = BoxWithConstraints {
  PressableField(
    label = label,
    value = time,
    support = support,
    onClick = onClick,
    modifier = focus.modifier,
    textStyle = timeFieldStyle(),
    trailingIcon = fieldIcon(Res.drawable.ic_home_clock).takeIf { widthWithoutIcon + fieldIconWidth() <= maxWidth },
    maxLines = Int.MAX_VALUE,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
@ReadOnlyComposable
internal fun timeFieldStyle(): TextStyle = MaterialTheme.typography.titleLargeEmphasized.tabularFigures()
