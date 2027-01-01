package dev.marzahn.tabs.ui.medications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.FirstLineIcon
import dev.marzahn.tabs.ui.common.NeutralStatusCircle
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.RowText
import dev.marzahn.tabs.ui.common.SegmentedRow
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonStyle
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
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

private val LowStockIconSize = 16.dp

@Composable
internal fun ActiveMedicationRow(
  item: ActiveMedicationItem,
  shape: CornerBasedShape,
  is24Hour: Boolean,
  onClick: () -> Unit,
) {
  val spokenSchedule = formatScheduleSummary(item, is24Hour, Res.string.medications_schedule_summary_spoken)
  val spoken = formatSpokenRow(item, spokenSchedule)
  MedicationRow(
    item = item,
    line = formatScheduleSummary(item, is24Hour),
    spoken = spoken,
    icon = Res.drawable.ic_home_pill,
    shape = shape,
    interaction = RowInteraction.Click(onClick = onClick),
    trailing = null,
  )
}

@Composable
internal fun ArchivedMedicationRow(
  item: ArchivedMedicationItem,
  shape: CornerBasedShape,
  isRestoring: Boolean,
  onRestore: () -> Unit,
) {
  val archivedDate = formatArchivedDate(item.archivedDate)
  val spoken = formatSpokenRow(item, archivedDate)
  MedicationRow(
    item = item,
    line = archivedDate,
    spoken = spoken,
    icon = Res.drawable.ic_medications_archive,
    shape = shape,
    trailing = {
      RestoreButton(
        medicationName = item.medication.name,
        isRestoring = isRestoring,
        onRestore = onRestore,
      )
    },
  )
}

@Suppress("LongParameterList")
@Composable
private fun MedicationRow(
  item: MedicationItem,
  line: String,
  spoken: String,
  icon: DrawableResource,
  shape: CornerBasedShape,
  trailing: @Composable (() -> Unit)?,
  interaction: RowInteraction = RowInteraction.None,
) {
  SegmentedRow(
    text = RowText(item.medication.displayLabel(), line, spoken, hasTabularSubtitle = true),
    shape = shape,
    leadingIcon = { NeutralStatusCircle(icon) },
    interaction = interaction,
    belowSubtitle = { StockLine(item) },
    trailing = trailing,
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
  TabsButton(
    label = stringResource(Res.string.medications_restore_button),
    onClick = onRestore,
    style = TabsButtonStyle.Tonal,
    modifier = Modifier.semantics { contentDescription = restoreDescription },
    enabled = !isRestoring,
  )
}
