package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.marzahn.tabs.ui.common.FilledStatusCircle
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_home_pill
import dev.marzahn.tabs.ui.resources.ic_medications_archive
import dev.marzahn.tabs.ui.resources.medications_restore_button
import dev.marzahn.tabs.ui.resources.medications_restore_content_description
import dev.marzahn.tabs.ui.theme.TabsTheme
import dev.marzahn.tabs.ui.theme.tabularFigures
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ActiveMedicationRow(
  item: ActiveMedicationItem,
  shape: Shape,
  is24Hour: Boolean,
  onClick: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  val label = item.medication.displayLabel()
  val scheduleSummary = formatScheduleSummary(item, is24Hour)

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .clickable(role = Role.Button, onClick = onClick),
    shape = shape,
    color = TabsTheme.colors.rowContainer,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = sizes.rowMinHeight)
        .padding(horizontal = spacing.large, vertical = spacing.medium),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_home_pill,
      )
      Spacer(modifier = Modifier.width(spacing.large))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = scheduleSummary,
          style = MaterialTheme.typography.bodyMedium.tabularFigures(),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun ArchivedMedicationRow(
  item: ArchivedMedicationItem,
  shape: Shape,
  isRestoring: Boolean,
  onRestore: () -> Unit,
) {
  val spacing = TabsTheme.spacing
  val sizes = TabsTheme.sizes
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = shape,
    color = TabsTheme.colors.rowContainer,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = sizes.rowMinHeight)
        .padding(horizontal = spacing.large, vertical = spacing.medium),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_medications_archive,
      )
      Spacer(modifier = Modifier.width(spacing.large))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.medication.displayLabel(),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = formatArchivedDate(item.archivedDate),
          style = MaterialTheme.typography.bodyMedium.tabularFigures(),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(spacing.medium))
      RestoreButton(
        medicationName = item.medication.name,
        isRestoring = isRestoring,
        onRestore = onRestore,
      )
    }
  }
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
