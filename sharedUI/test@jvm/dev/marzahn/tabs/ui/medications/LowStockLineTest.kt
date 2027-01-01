package dev.marzahn.tabs.ui.medications

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.ui.test.runComposeUiTestOnAPhoneSetTo
import dev.marzahn.tabs.ui.common.segmentedItemShape
import dev.marzahn.tabs.ui.theme.TabsTheme
import java.util.Locale
import kotlin.test.Test

private val samplex = Medication(
  name = "Samplex",
  strength = "200 mg",
  form = MedicationForm.Tablet,
  unit = "tablet",
  isAsNeeded = true,
)

@OptIn(ExperimentalTestApi::class)
class LowStockLineTest {
  @Test
  fun aLowStockSaysSoAfterWhatIsLeft() = showRow(StockLevel.Left(StockQuantity.of(Amount.parse("6")))) {
    onNodeWithText("6 tablets left · running low", useUnmergedTree = true).assertExists()
    onNodeWithContentDescription("Samplex 200 mg, As needed, 6 tablets left, running low").assertExists()
  }

  @Test
  fun noneLeftKeepsItsWordsAndIsReadAsLow() = showRow(StockLevel.NoneLeft) {
    onNodeWithText("None left", useUnmergedTree = true).assertExists()
    onNodeWithContentDescription("Samplex 200 mg, As needed, none left, running low").assertExists()
  }

  private fun showRow(level: StockLevel, test: ComposeUiTest.() -> Unit) = runComposeUiTestOnAPhoneSetTo(Locale.UK) {
    val item = ActiveMedicationItem(samplex, ActiveMedicationSchedule.AsNeeded, level, isStockLow = true)
    setContent {
      TabsTheme {
        MedicationRow(
          item = item,
          shape = segmentedItemShape(0, 1),
          is24Hour = true,
          isRestoring = false,
          actions = MedicationRowActions(onEdit = {}, onRestore = {}),
        )
      }
    }
    test()
  }
}
