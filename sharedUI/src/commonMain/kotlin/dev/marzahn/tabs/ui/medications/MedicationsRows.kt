package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.marzahn.tabs.ui.common.FilledStatusCircle
import dev.marzahn.tabs.ui.common.MedicationRowCard
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_pill
import dev.marzahn.tabs.ui.resources.ic_medications_archive
import dev.marzahn.tabs.ui.resources.medications_restore_button
import dev.marzahn.tabs.ui.resources.medications_restore_content_description
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ActiveMedicationRow(
  item: ActiveMedicationItem,
  shape: Shape,
  is24Hour: Boolean,
  onClick: () -> Unit,
) {
  MedicationRowCard(
    label = item.medication.displayLabel(),
    subtitle = formatScheduleSummary(item, is24Hour),
    tabularSubtitle = true,
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .clickable(role = Role.Button, onClick = onClick),
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_home_pill,
      )
    },
  )
}

@Composable
internal fun ArchivedMedicationRow(
  item: ArchivedMedicationItem,
  shape: Shape,
  isRestoring: Boolean,
  onRestore: () -> Unit,
) {
  MedicationRowCard(
    label = item.medication.displayLabel(),
    subtitle = formatArchivedDate(item.archivedDate),
    tabularSubtitle = true,
    modifier = Modifier.fillMaxWidth(),
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_medications_archive,
      )
    },
    trailing = {
      Spacer(modifier = Modifier.width(TabsTheme.spacing.medium))
      RestoreButton(
        medicationName = item.medication.name,
        isRestoring = isRestoring,
        onRestore = onRestore,
      )
    },
  )
}

@Composable
private fun RestoreButton(
  medicationName: String,
  isRestoring: Boolean,
  onRestore: () -> Unit,
) {
  val restoreDescription = stringResource(
    Res.string.medications_restore_content_description,
    medicationName,
  )
  FilledTonalButton(
    onClick = onRestore,
    enabled = !isRestoring,
    colors = ButtonDefaults.filledTonalButtonColors(
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
    modifier = Modifier
      .heightIn(min = TabsTheme.sizes.inlineButtonHeight)
      .semantics { contentDescription = restoreDescription },
  ) {
    Text(
      text = stringResource(Res.string.medications_restore_button),
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
