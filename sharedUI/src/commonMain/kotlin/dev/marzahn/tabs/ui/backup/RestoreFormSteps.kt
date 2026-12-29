package dev.marzahn.tabs.ui.backup

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import dev.marzahn.tabs.ui.addmedication.FormInfoCard
import dev.marzahn.tabs.ui.addmedication.FormNoteCard
import dev.marzahn.tabs.ui.common.FormScrollColumn
import dev.marzahn.tabs.ui.common.countStringResource
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatLongDate
import dev.marzahn.tabs.ui.common.fullWeekdayRes
import dev.marzahn.tabs.ui.common.rememberScreenReader
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_restore_confirm_title
import dev.marzahn.tabs.ui.resources.backup_restore_holds
import dev.marzahn.tabs.ui.resources.backup_restore_medications_more
import dev.marzahn.tabs.ui.resources.backup_restore_medications_one
import dev.marzahn.tabs.ui.resources.backup_restore_password_body
import dev.marzahn.tabs.ui.resources.backup_restore_password_info
import dev.marzahn.tabs.ui.resources.backup_restore_password_missing
import dev.marzahn.tabs.ui.resources.backup_restore_password_title
import dev.marzahn.tabs.ui.resources.backup_restore_password_wrong
import dev.marzahn.tabs.ui.resources.backup_restore_replaces_body_more
import dev.marzahn.tabs.ui.resources.backup_restore_replaces_body_one
import dev.marzahn.tabs.ui.resources.backup_restore_replaces_title
import dev.marzahn.tabs.ui.resources.backup_restore_saved
import dev.marzahn.tabs.ui.resources.backup_restore_saved_at
import dev.marzahn.tabs.ui.resources.backup_restore_since_saved
import dev.marzahn.tabs.ui.resources.ic_backup_warning
import dev.marzahn.tabs.ui.resources.settings_error
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.time.rememberIs24HourFormat
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RestoreStepIntro(
  title: StringResource,
  body: StringResource,
  horizontalAlignment: Alignment.Horizontal = Alignment.Start,
  textAlign: TextAlign = TextAlign.Start,
) {
  Column(
    horizontalAlignment = horizontalAlignment,
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.small),
  ) {
    RestoreStepTitle(title, textAlign)
    SecondaryText(body, MaterialTheme.typography.bodyLarge, textAlign)
  }
}

@Composable
private fun SecondaryText(text: StringResource, style: TextStyle, textAlign: TextAlign = TextAlign.Start) {
  Text(stringResource(text), color = MaterialTheme.colorScheme.onSurfaceVariant, style = style, textAlign = textAlign)
}

@Composable
private fun RestoreStepTitle(title: StringResource, textAlign: TextAlign = TextAlign.Start) {
  val style = MaterialTheme.typography.headlineSmall
  Text(stringResource(title), Modifier.focusedHeading(), textAlign = textAlign, style = style)
}

@Composable
private fun Modifier.focusedHeading(): Modifier {
  val focus = remember { FocusRequester() }
  SideEffect(focus) { focus.requestFocus() }
  return focusRequester(focus).focusable().semantics { heading() }
}

@Composable
internal fun MedicationsUnreadableStep(innerPadding: PaddingValues) {
  FormScrollColumn(innerPadding) { Text(stringResource(Res.string.settings_error), Modifier.focusedHeading()) }
}

@Composable
internal fun RestorePasswordStep(
  step: RestoreStep.EnteringPassword,
  innerPadding: PaddingValues,
  onChangePassword: (String) -> Unit,
  onOpen: () -> Unit,
) {
  val focus = remember { FocusRequester() }
  val screenReader = rememberScreenReader()
  val errorText = when (step.error) {
    RestorePasswordError.Missing -> stringResource(Res.string.backup_restore_password_missing)
    RestorePasswordError.Wrong -> stringResource(Res.string.backup_restore_password_wrong)
    null -> null
  }
  FormScrollColumn(innerPadding, sectionSpacing = TabsTheme.spacing.extraLarge) {
    RestoreStepIntro(Res.string.backup_restore_password_title, Res.string.backup_restore_password_body)
    PasswordField(
      initialPassword = step.password,
      onPasswordChange = onChangePassword,
      labels = PasswordFieldLabels.Password,
      enabled = !step.isChecking,
      imeAction = ImeAction.Done,
      onImeAction = onOpen,
      errorText = errorText,
      modifier = Modifier.focusRequester(focus),
    )
    FormInfoCard(heading = null, text = stringResource(Res.string.backup_restore_password_info))
  }
  SideEffect(step.refusals) {
    if (errorText != null) {
      focus.requestFocus()
      screenReader.announce(errorText)
    }
  }
}

@Composable
internal fun RestoreConfirmationStep(step: RestoreStep.Confirming, innerPadding: PaddingValues) {
  FormScrollColumn(innerPadding, sectionSpacing = TabsTheme.spacing.extraLarge) {
    RestoreStepTitle(Res.string.backup_restore_confirm_title)
    Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.hairline)) {
      Fact(Res.string.backup_restore_saved, formatSavedAt(step.savedAt), index = 0)
      Fact(
        label = Res.string.backup_restore_holds,
        value = countStringResource(
          step.backup.medicationCount,
          one = Res.string.backup_restore_medications_one,
          more = Res.string.backup_restore_medications_more,
        ),
        index = 1,
      )
    }
    Column(verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.medium)) {
      if (step.medicationsInTabs > 0) {
        FormNoteCard(
          leadingIcon = Res.drawable.ic_backup_warning,
          heading = stringResource(Res.string.backup_restore_replaces_title),
          text = countStringResource(
            step.medicationsInTabs,
            one = Res.string.backup_restore_replaces_body_one,
            more = Res.string.backup_restore_replaces_body_more,
          ),
        )
      }
      FormInfoCard(heading = null, text = stringResource(Res.string.backup_restore_since_saved))
    }
  }
}

@Composable
private fun formatSavedAt(savedAt: LocalDateTime): String = stringResource(
  Res.string.backup_restore_saved_at,
  stringResource(fullWeekdayRes(savedAt.dayOfWeek)),
  formatLongDate(savedAt.date),
  formatClockTime(savedAt.time, rememberIs24HourFormat()),
)

@Composable
private fun Fact(label: StringResource, value: String, index: Int) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(TabsTheme.colors.rowContainer, segmentedItemShape(index, count = 2))
      .padding(TabsTheme.spacing.large)
      .semantics(mergeDescendants = true) {},
    verticalArrangement = Arrangement.spacedBy(TabsTheme.spacing.hairline),
  ) {
    SecondaryText(label, MaterialTheme.typography.bodyMedium)
    Text(text = value, style = MaterialTheme.typography.bodyLarge)
  }
}
