package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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

@Suppress("LongParameterList")
@Composable
internal fun PasswordField(
  password: String,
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
  OutlinedTextField(
    value = password,
    onValueChange = onPasswordChange,
    enabled = enabled,
    label = { Text(stringResource(labels.field)) },
    singleLine = true,
    shape = MaterialTheme.shapes.extraSmall,
    isError = errorText != null,
    supportingText = (errorText ?: helpText)?.let { { Text(it) } },
    trailingIcon = {
      VisibilityButton(isShown = isShown, labels = labels, enabled = enabled, onToggle = { isShown = !isShown })
    },
    visualTransformation = if (isShown) VisualTransformation.None else PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(
      capitalization = KeyboardCapitalization.None,
      autoCorrectEnabled = false,
      keyboardType = KeyboardType.Password,
      imeAction = imeAction,
    ),
    keyboardActions = KeyboardActions { onImeAction() },
    modifier = modifier
      .fillMaxWidth()
      .semantics {
        password()
        if (errorText != null) error(errorText)
      },
  )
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
