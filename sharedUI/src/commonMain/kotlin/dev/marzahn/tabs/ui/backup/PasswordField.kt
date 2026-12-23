package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_password_hidden
import dev.marzahn.tabs.ui.resources.backup_password_shown
import dev.marzahn.tabs.ui.resources.ic_backup_visibility
import dev.marzahn.tabs.ui.resources.ic_backup_visibility_off
import org.jetbrains.compose.resources.painterResource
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
  helpText: String? = null,
  errorText: String? = null,
) {
  var isShown by remember { mutableStateOf(false) }
  LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { isShown = false }
  val typed = remember { TypedPassword(initialPassword) }
  val currentOnPasswordChange by rememberUpdatedState(onPasswordChange)
  LaunchedEffect(typed) {
    snapshotFlow { typed.state.text.toString() }.collect { typed.reportChange(currentOnPasswordChange) }
  }
  OutlinedSecureTextField(
    state = typed.state,
    enabled = enabled,
    label = { Text(stringResource(labels.field)) },
    shape = MaterialTheme.shapes.extraSmall,
    isError = errorText != null,
    supportingText = (errorText ?: helpText)?.let { { Text(it) } },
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
    modifier = modifier
      .fillMaxWidth()
      .semantics {
        password()
        if (!isShown) editableText = AnnotatedString(HIDDEN_CHARACTER.repeat(typed.state.text.length))
        if (errorText != null) error(errorText)
      },
  )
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
  IconButton(
    enabled = enabled,
    onClick = {
      onToggle()
      screenReader.announce(toggledText)
    },
  ) {
    Icon(painterResource(icon), contentDescription = stringResource(if (isShown) labels.hide else labels.show))
  }
}
