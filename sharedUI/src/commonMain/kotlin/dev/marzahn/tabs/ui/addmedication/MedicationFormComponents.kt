package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import dev.marzahn.tabs.ui.common.ButtonHelp
import dev.marzahn.tabs.ui.common.ConnectedToggleGroup
import dev.marzahn.tabs.ui.common.FormInfoCard
import dev.marzahn.tabs.ui.common.FormPart
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.HelpText
import dev.marzahn.tabs.ui.common.ReadOnlyField
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.fieldIcon
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_when_as_needed
import dev.marzahn.tabs.ui.resources.add_medication_when_as_needed_info
import dev.marzahn.tabs.ui.resources.add_medication_when_help
import dev.marzahn.tabs.ui.resources.add_medication_when_on_schedule
import dev.marzahn.tabs.ui.resources.add_medication_when_section
import dev.marzahn.tabs.ui.resources.edit_medication_archive_button
import dev.marzahn.tabs.ui.resources.edit_medication_archive_help
import dev.marzahn.tabs.ui.resources.edit_medication_delete_button
import dev.marzahn.tabs.ui.resources.edit_medication_delete_help
import dev.marzahn.tabs.ui.resources.edit_medication_section_archive
import dev.marzahn.tabs.ui.resources.edit_medication_section_archive_or_delete
import dev.marzahn.tabs.ui.resources.ic_addmed_delete
import dev.marzahn.tabs.ui.resources.ic_addmed_lock
import dev.marzahn.tabs.ui.resources.ic_medications_archive
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LockedFormField(
  label: String,
  value: String,
  helpText: String?,
  modifier: Modifier = Modifier,
) {
  ReadOnlyField(
    value = value,
    label = label,
    trailingIcon = fieldIcon(Res.drawable.ic_addmed_lock),
    supportingText = helpText,
    modifier = modifier,
  )
}

private enum class ScheduleKind {
  OnSchedule,
  AsNeeded,
}

private fun scheduleKindLabelRes(kind: ScheduleKind): StringResource = when (kind) {
  ScheduleKind.OnSchedule -> Res.string.add_medication_when_on_schedule
  ScheduleKind.AsNeeded -> Res.string.add_medication_when_as_needed
}

@Composable
internal fun WhenAndScheduleSections(
  isAsNeeded: Boolean,
  onSelect: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  scheduleSections: @Composable (Modifier) -> Unit,
) = Column(modifier) {
  val spacing = TabsTheme.spacing
  val selected = if (isAsNeeded) ScheduleKind.AsNeeded else ScheduleKind.OnSchedule
  FormSection(stringResource(Res.string.add_medication_when_section)) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
      ConnectedToggleGroup(
        options = ScheduleKind.entries,
        selected = selected,
        label = { kind -> stringResource(scheduleKindLabelRes(kind)) },
        enabled = true,
        onSelect = { kind -> onSelect(kind == ScheduleKind.AsNeeded) },
      )
      HelpText(stringResource(Res.string.add_medication_when_help))
    }
  }
  FormPart(shown = selected) { kind ->
    when (kind) {
      ScheduleKind.OnSchedule -> scheduleSections(Modifier.padding(top = spacing.section))
      ScheduleKind.AsNeeded -> FormInfoCard(
        heading = null,
        text = stringResource(Res.string.add_medication_when_as_needed_info),
        modifier = Modifier.padding(top = spacing.medium),
      )
    }
  }
}

@Composable
internal fun ArchiveDeleteSection(
  canDelete: Boolean,
  enabled: Boolean,
  onArchive: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val headingRes = if (canDelete) {
    Res.string.edit_medication_section_archive_or_delete
  } else {
    Res.string.edit_medication_section_archive
  }

  FormSection(
    title = stringResource(headingRes),
    modifier = modifier,
  ) {
    Column {
      TabsButton(
        label = stringResource(Res.string.edit_medication_archive_button),
        onClick = onArchive,
        style = TabsButtonStyle.Outlined,
        modifier = Modifier.fillMaxWidth(),
        icon = Res.drawable.ic_medications_archive,
        enabled = enabled,
      )
      ButtonHelp(stringResource(Res.string.edit_medication_archive_help))
    }
    if (canDelete) {
      DeleteMedicationBlock(enabled = enabled, onDelete = onDelete)
    }
  }
}

@Composable
private fun DeleteMedicationBlock(
  enabled: Boolean,
  onDelete: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(spacing.extraSmall),
  ) {
    TabsButton(
      label = stringResource(Res.string.edit_medication_delete_button),
      onClick = onDelete,
      style = TabsButtonStyle.Text,
      icon = Res.drawable.ic_addmed_delete,
      enabled = enabled,
    )
    HelpText(stringResource(Res.string.edit_medication_delete_help), textAlign = TextAlign.Center)
  }
}
