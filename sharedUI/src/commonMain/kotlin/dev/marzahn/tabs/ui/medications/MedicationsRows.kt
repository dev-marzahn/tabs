package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.FilledStatusCircle
import dev.marzahn.tabs.ui.common.FirstLineIcon
import dev.marzahn.tabs.ui.common.MedicationRowCard
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_backup_warning
import dev.marzahn.tabs.ui.resources.ic_home_pill
import dev.marzahn.tabs.ui.resources.ic_medications_archive
import dev.marzahn.tabs.ui.resources.medications_restore_button
import dev.marzahn.tabs.ui.resources.medications_restore_content_description
import dev.marzahn.tabs.ui.resources.medications_schedule_summary_spoken
import dev.marzahn.tabs.ui.resources.stock_level_running_low
import dev.marzahn.tabs.ui.stock.StockDetail
import dev.marzahn.tabs.ui.stock.StockWording
import dev.marzahn.tabs.ui.stock.formatStockLevel
import dev.marzahn.tabs.ui.theme.TabsTheme
import org.jetbrains.compose.resources.stringResource

private val LowStockIconSize = 16.dp

@Composable
internal fun ActiveMedicationRow(
  item: ActiveMedicationItem,
  shape: Shape,
  is24Hour: Boolean,
  onClick: () -> Unit,
) {
  val spokenSchedule = formatScheduleSummary(item, is24Hour, Res.string.medications_schedule_summary_spoken)
  val spoken = formatSpokenRow(item, spokenSchedule)
  MedicationRowCard(
    label = item.medication.displayLabel(),
    subtitle = formatScheduleSummary(item, is24Hour),
    tabularSubtitle = true,
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .semantics { contentDescription = spoken }
      .clickable(role = Role.Button, onClick = onClick),
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_home_pill,
      )
    },
    belowSubtitle = { StockLine(item) },
  )
}

@Composable
internal fun ArchivedMedicationRow(
  item: ArchivedMedicationItem,
  shape: Shape,
  isRestoring: Boolean,
  onRestore: () -> Unit,
) {
  val archivedDate = formatArchivedDate(item.archivedDate)
  val spoken = formatSpokenRow(item, archivedDate)
  MedicationRowCard(
    label = item.medication.displayLabel(),
    subtitle = archivedDate,
    tabularSubtitle = true,
    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken }.fillMaxWidth(),
    shape = shape,
    leadingIcon = {
      FilledStatusCircle(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = Res.drawable.ic_medications_archive,
      )
    },
    belowSubtitle = { StockLine(item) },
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
private fun StockLine(item: MedicationItem) {
  val level = item.stockLevel ?: return
  val text = formatStockLevel(level, StockWording.Shown, item.medication.unit)
  when {
    !item.isStockLow -> StockDetail(text)
    level is StockLevel.Left -> LowStockLine(stringResource(Res.string.stock_level_running_low, text))
    else -> LowStockLine(text)
  }
}

@Composable
private fun LowStockLine(text: String) {
  Row(horizontalArrangement = Arrangement.spacedBy(TabsTheme.spacing.extraSmall)) {
    FirstLineIcon(Res.drawable.ic_backup_warning, LowStockIconSize, tint = MaterialTheme.colorScheme.tertiary)
    StockDetail(text, color = MaterialTheme.colorScheme.tertiary)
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
