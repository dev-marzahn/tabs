package dev.marzahn.tabs.ui.medications

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.FirstLineIcon
import dev.marzahn.tabs.ui.common.NeutralStatusCircle
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.RowText
import dev.marzahn.tabs.ui.common.STACKED_FONT_SCALE_THRESHOLD
import dev.marzahn.tabs.ui.common.SegmentedRow
import dev.marzahn.tabs.ui.common.TabsButton
import dev.marzahn.tabs.ui.common.TabsButtonStyle
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.ic_backup_warning
import dev.marzahn.tabs.ui.resources.ic_home_pill_outline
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

internal class MedicationRowActions(val onEdit: (Long) -> Unit, val onRestore: (Medication) -> Unit)

@Composable
internal fun MedicationRow(
  item: MedicationItem,
  shape: CornerBasedShape,
  is24Hour: Boolean,
  isRestoring: Boolean,
  actions: MedicationRowActions,
) {
  val isStacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE_THRESHOLD
  val archived = updateTransition(item is ArchivedMedicationItem, label = "archived")
  val restoreButton = @Composable {
    archived.MovingRestoreButton(
      medicationName = item.medication.name,
      isEnabled = item is ArchivedMedicationItem && !isRestoring,
      goesTowards = if (isStacked) Alignment.TopStart else Alignment.CenterEnd,
      onRestore = { actions.onRestore(item.medication) },
    )
  }
  val isRestoreAtTheEnd = !isStacked && (archived.currentState || archived.targetState)
  SegmentedRow(
    text = item.rowText(is24Hour),
    shape = shape,
    leadingIcon = { NeutralStatusCircle(item.icon) },
    interaction = when (item) {
      is ActiveMedicationItem -> RowInteraction.Click { actions.onEdit(item.medication.id) }
      is ArchivedMedicationItem -> RowInteraction.None
    },
    belowSubtitle = {
      StockLine(item)
      if (isStacked) restoreButton()
    },
    trailing = restoreButton.takeIf { isRestoreAtTheEnd },
  )
}

private val MedicationItem.icon
  get() = when (this) {
    is ActiveMedicationItem -> Res.drawable.ic_home_pill_outline
    is ArchivedMedicationItem -> Res.drawable.ic_medications_archive
  }

@Composable
private fun MedicationItem.rowText(is24Hour: Boolean): RowText {
  val (shown, spoken) = when (this) {
    is ActiveMedicationItem ->
      formatScheduleSummary(this, is24Hour) to
        formatScheduleSummary(this, is24Hour, Res.string.medications_schedule_summary_spoken)
    is ArchivedMedicationItem -> formatArchivedDate(archivedDate).let { it to it }
  }
  return RowText(medication.displayLabel(), shown, formatSpokenRow(this, spoken), hasTabularSubtitle = true)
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Transition<Boolean>.MovingRestoreButton(
  medicationName: String,
  isEnabled: Boolean,
  goesTowards: Alignment,
  onRestore: () -> Unit,
) {
  val motion = MaterialTheme.motionScheme
  val restoreDescription = stringResource(Res.string.medications_restore_content_description, medicationName)
  val goes = fadeOut(motion.fastEffectsSpec()) + shrinkOut(snap(), goesTowards, clip = false) { IntSize.Zero }
  AnimatedVisibility(visible = { it }, enter = fadeIn(motion.defaultEffectsSpec()), exit = goes) {
    TabsButton(
      label = stringResource(Res.string.medications_restore_button),
      onClick = onRestore,
      style = TabsButtonStyle.Tonal,
      modifier = Modifier.semantics { contentDescription = restoreDescription },
      enabled = isEnabled,
    )
  }
}
