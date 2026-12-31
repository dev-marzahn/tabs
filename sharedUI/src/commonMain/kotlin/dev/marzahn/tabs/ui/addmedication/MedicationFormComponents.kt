package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.ConnectedToggleGroup
import dev.marzahn.tabs.ui.common.FormInfoCard
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.ReadOnlyField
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
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ActionButtonHeight = 40.dp
private val ActionIconSize = 18.dp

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
internal fun WhenSection(
  isAsNeeded: Boolean,
  onSelect: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  FormSection(
    title = stringResource(Res.string.add_medication_when_section),
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
      ConnectedToggleGroup(
        options = ScheduleKind.entries,
        selected = if (isAsNeeded) ScheduleKind.AsNeeded else ScheduleKind.OnSchedule,
        label = { kind -> stringResource(scheduleKindLabelRes(kind)) },
        enabled = true,
        onSelect = { kind -> onSelect(kind == ScheduleKind.AsNeeded) },
      )
      Text(
        text = stringResource(Res.string.add_medication_when_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (isAsNeeded) {
      FormInfoCard(heading = null, text = stringResource(Res.string.add_medication_when_as_needed_info))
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
  val spacing = TabsTheme.spacing
  val headingRes = if (canDelete) {
    Res.string.edit_medication_section_archive_or_delete
  } else {
    Res.string.edit_medication_section_archive
  }

  FormSection(
    title = stringResource(headingRes),
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
      OutlinedButton(
        onClick = onArchive,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = ActionButtonHeight),
      ) {
        Icon(
          painter = painterResource(Res.drawable.ic_medications_archive),
          contentDescription = null,
          modifier = Modifier.size(ActionIconSize),
        )
        Spacer(Modifier.width(spacing.small))
        Text(text = stringResource(Res.string.edit_medication_archive_button))
      }
      Text(
        text = stringResource(Res.string.edit_medication_archive_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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
    TextButton(
      onClick = onDelete,
      enabled = enabled,
      modifier = Modifier.heightIn(min = TabsTheme.sizes.minTouchTarget),
    ) {
      Icon(
        painter = painterResource(Res.drawable.ic_addmed_delete),
        contentDescription = null,
        modifier = Modifier.size(ActionIconSize),
      )
      Spacer(Modifier.width(spacing.small))
      Text(text = stringResource(Res.string.edit_medication_delete_button))
    }
    Text(
      text = stringResource(Res.string.edit_medication_delete_help),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}
