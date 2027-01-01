package dev.marzahn.tabs.ui.addmedication

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import dev.marzahn.tabs.logic.model.formatUnitWithoutNumber
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.common.ActionRow
import dev.marzahn.tabs.ui.common.FormInfoCard
import dev.marzahn.tabs.ui.common.FormSection
import dev.marzahn.tabs.ui.common.RowInteraction
import dev.marzahn.tabs.ui.common.TypingPause
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.edit_medication_section_stock
import dev.marzahn.tabs.ui.resources.edit_medication_stock_change_help
import dev.marzahn.tabs.ui.resources.edit_medication_stock_set
import dev.marzahn.tabs.ui.resources.edit_medication_stock_set_help
import dev.marzahn.tabs.ui.resources.edit_medication_stock_unit_changed
import dev.marzahn.tabs.ui.resources.edit_medication_unit_stops_stock
import dev.marzahn.tabs.ui.resources.ic_stock_shelves
import dev.marzahn.tabs.ui.stock.formatStockExcess
import dev.marzahn.tabs.ui.stock.formatStockLeft
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StockSection(edit: MedicationFormMode.Edit, isUnitChanged: Boolean, onOpen: () -> Unit) {
  val level = edit.stockLevel
  val savedUnit = edit.savedMedication.unit
  FormSection(title = stringResource(Res.string.edit_medication_section_stock)) {
    ActionRow(
      label = level?.let { formatStockLeft(it, savedUnit) } ?: stringResource(Res.string.edit_medication_stock_set),
      subtitle = when {
        isUnitChanged -> stringResource(Res.string.edit_medication_stock_unit_changed)
        level == null -> stringResource(Res.string.edit_medication_stock_set_help)
        level is StockLevel.TakenBeyondCount -> formatStockExcess(level, savedUnit)
        else -> stringResource(Res.string.edit_medication_stock_change_help)
      },
      icon = Res.drawable.ic_stock_shelves,
      interaction = RowInteraction.Click(isEnabled = !isUnitChanged, onClick = onOpen),
    )
  }
}

@Composable
internal fun UnitStopsStockCard(savedUnit: String, typedUnit: String, modifier: Modifier = Modifier) {
  var hasTypingPaused by remember { mutableStateOf(false) }
  LaunchedEffect(typedUnit) {
    delay(TypingPause)
    hasTypingPaused = true
  }
  key(hasTypingPaused) {
    FormInfoCard(
      heading = null,
      text = stringResource(Res.string.edit_medication_unit_stops_stock, formatUnitWithoutNumber(savedUnit)),
      modifier = modifier.semantics(mergeDescendants = true) {
        if (hasTypingPaused) liveRegion = LiveRegionMode.Polite
      },
    )
  }
}
