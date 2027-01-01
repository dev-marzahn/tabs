package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.marzahn.tabs.ui.common.FieldSupport
import dev.marzahn.tabs.ui.common.FieldSupportPart
import dev.marzahn.tabs.ui.common.TabsIconButton
import dev.marzahn.tabs.ui.common.TabsIconButtonStyle
import dev.marzahn.tabs.ui.common.UnseenSupport
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.common.staysInViewWhileFocused
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_password_hidden
import dev.marzahn.tabs.ui.resources.backup_password_shown
import dev.marzahn.tabs.ui.resources.ic_backup_visibility
import dev.marzahn.tabs.ui.resources.ic_backup_visibility_off
import org.jetbrains.compose.resources.stringResource

private const val HIDDEN_CHARACTER = "•"

@Suppress("LongParameterList")
@Composable
internal fun PasswordField(
  initialPassword: String,
  onPasswordChange: (String) -> Unit,
  labels: PasswordFieldLabels,
  enabled: Boolean,
  imeAction: ImeAction,
  onImeAction: () -> Unit,
  modifier: Modifier = Modifier,
  support: FieldSupport? = null,
) {
  var isShown by remember { mutableStateOf(false) }
  LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { isShown = false }
  val typed = remember { TypedPassword(initialPassword) }
  val currentOnPasswordChange by rememberUpdatedState(onPasswordChange)
  LaunchedEffect(typed) {
    snapshotFlow { typed.state.text.toString() }.collect { typed.reportChange(currentOnPasswordChange) }
  }
  Column(modifier.staysInViewWhileFocused()) {
    OutlinedSecureTextField(
      state = typed.state,
      enabled = enabled,
      label = {
        Row {
          Text(stringResource(labels.field))
          if (support != null) UnseenSupport(support)
        }
      },
      shape = MaterialTheme.shapes.medium,
      isError = support?.isError == true,
      trailingIcon = {
        VisibilityButton(isShown = isShown, labels = labels, enabled = enabled, onToggle = { isShown = !isShown })
      },
      textObfuscationMode = if (isShown) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
      keyboardOptions = KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Password,
        imeAction = imeAction,
      ),
      onKeyboardAction = {
        typed.reportChange(onPasswordChange)
        onImeAction()
      },
      modifier = Modifier
        .fillMaxWidth()
        .semantics {
          if (!isShown) editableText = AnnotatedString(HIDDEN_CHARACTER.repeat(typed.state.text.length))
          if (support?.isError == true) error(support.text)
        },
    )
    FieldSupportPart(support)
  }
}

private class TypedPassword(password: String) {
  val state = TextFieldState(password)
  private var reported = password

  fun reportChange(onPasswordChange: (String) -> Unit) {
    val text = state.text.toString()
    if (text != reported) {
      reported = text
      onPasswordChange(text)
    }
  }
}

@Composable
private fun VisibilityButton(
  isShown: Boolean,
  labels: PasswordFieldLabels,
  enabled: Boolean,
  onToggle: () -> Unit,
) {
  val screenReader = rememberScreenReader()
  val toggledText = stringResource(if (isShown) Res.string.backup_password_hidden else Res.string.backup_password_shown)
  val icon = if (isShown) Res.drawable.ic_backup_visibility_off else Res.drawable.ic_backup_visibility
  TabsIconButton(
    icon = icon,
    label = stringResource(if (isShown) labels.hide else labels.show),
    onClick = {
      onToggle()
      screenReader.announce(toggledText)
    },
    style = TabsIconButtonStyle.Plain,
    enabled = enabled,
  )
}
