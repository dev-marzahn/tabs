package dev.marzahn.tabs.ui.addmedication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.ui.common.FormSection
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
import dev.marzahn.tabs.ui.resources.ic_addmed_info
import dev.marzahn.tabs.ui.resources.ic_addmed_lock
import dev.marzahn.tabs.ui.resources.ic_medications_archive
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ConnectedButtonHeight = 44.dp
private val InfoCardIconSize = 20.dp
private val ActionButtonHeight = 40.dp
private val ActionIconSize = 18.dp
private const val DISABLED_SELECTION_ALPHA = 0.24f

internal enum class ToggleSegmentPosition {
  Leading,
  Middle,
  Trailing,
}

internal fun toggleSegmentPosition(index: Int, count: Int): ToggleSegmentPosition = when (index) {
  0 -> ToggleSegmentPosition.Leading
  count - 1 -> ToggleSegmentPosition.Trailing
  else -> ToggleSegmentPosition.Middle
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T> ConnectedToggleGroup(
  options: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  enabled: Boolean,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  val colors = ToggleButtonDefaults.colors(
    containerColor = TabsTheme.colors.toggleContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
    checkedContainerColor = MaterialTheme.colorScheme.primary,
    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
  )
  val selectedOptionColors = colors.copy(
    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = DISABLED_SELECTION_ALPHA),
    disabledContentColor = MaterialTheme.colorScheme.onSurface,
  )
  val padding = PaddingValues(horizontal = spacing.small, vertical = spacing.small)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Min)
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(spacing.hairline),
  ) {
    options.forEachIndexed { index, option ->
      val isSelected = selected == option
      val shapes = when (toggleSegmentPosition(index, options.size)) {
        ToggleSegmentPosition.Leading -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        ToggleSegmentPosition.Middle -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        ToggleSegmentPosition.Trailing -> ButtonGroupDefaults.connectedTrailingButtonShapes()
      }
      ToggleButton(
        checked = isSelected,
        onCheckedChange = { onSelect(option) },
        enabled = enabled,
        shapes = shapes,
        colors = if (isSelected) selectedOptionColors else colors,
        contentPadding = padding,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .heightIn(min = ConnectedButtonHeight)
          .semantics {
            role = Role.RadioButton
            this.selected = isSelected
          },
      ) {
        Text(
          text = label(option),
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
internal fun FormInfoCard(heading: String?, text: String, modifier: Modifier = Modifier) {
  FormNoteCard(Res.drawable.ic_addmed_info, heading, text, modifier)
}

@Composable
internal fun FormNoteCard(
  leadingIcon: DrawableResource,
  heading: String?,
  text: String,
  modifier: Modifier = Modifier,
) {
  val spacing = TabsTheme.spacing
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shape = MaterialTheme.shapes.largeIncreased,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(spacing.large),
      horizontalArrangement = Arrangement.spacedBy(spacing.medium),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        painter = painterResource(leadingIcon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(InfoCardIconSize),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(spacing.extraSmall),
      ) {
        if (heading != null) {
          Text(text = heading, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
      }
    }
  }
}

@Composable
internal fun LockedFormField(
  label: String,
  value: String,
  helpText: String?,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = value,
    onValueChange = {},
    readOnly = true,
    singleLine = true,
    shape = MaterialTheme.shapes.extraSmall,
    label = { Text(label) },
    trailingIcon = {
      Icon(
        painter = painterResource(Res.drawable.ic_addmed_lock),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    supportingText = helpText?.let { { Text(it) } },
    modifier = modifier.fillMaxWidth(),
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
