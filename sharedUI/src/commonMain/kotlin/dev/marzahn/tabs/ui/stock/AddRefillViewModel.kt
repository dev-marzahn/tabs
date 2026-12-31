package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.ui.navigation.AddRefill
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Home

private const val CHOICE_KEY = "refill-choice"
private const val ANOTHER_QUANTITY = "another"

internal sealed interface RefillChoice {
  data class Pack(val size: Amount) : RefillChoice

  data object AnotherQuantity : RefillChoice
}

internal data class AddRefillContent(
  val stock: Stock,
  val packSizes: List<Amount>,
  val picked: RefillChoice?,
) : StockFormContent {
  override val isChanged: Boolean get() = picked != null
  val choice: RefillChoice? get() = if (packSizes.isEmpty()) RefillChoice.AnotherQuantity else picked
}

internal data class RefillPreview(val quantity: Amount, val level: StockLevel)

internal val StockFormUiState.Form<AddRefillContent>.afterRefill: RefillPreview?
  get() {
    val quantity = when (val choice = content.choice) {
      is RefillChoice.Pack -> choice.size
      RefillChoice.AnotherQuantity -> typedAmount
      null -> null
    }
    return quantity?.let { RefillPreview(it, content.stock.levelAfterRefill(it)) }
  }

internal class AddRefillViewModel(
  private val route: AddRefill,
  savedState: SavedStateHandle,
  private val packSizeFinder: PackSizeFinder,
  private val store: StockFormStore,
) : KeptStockFormViewModel<AddRefillContent>(route.medicationId, savedState, store) {
  private var savedChoice: String?
    get() = savedState[CHOICE_KEY]
    set(value) {
      savedState[CHOICE_KEY] = value
    }

  override val stockStoppedNotice =
    StockNotice.RefillNotAdded(if (route.openedFromToday) Home else EditMedication(route.medicationId))

  init {
    follow()
  }

  fun onChoose(choice: RefillChoice) = edit(StockFormField.Quantity) {
    savedChoice = when (choice) {
      is RefillChoice.Pack -> choice.size.toDecimalString()
      RefillChoice.AnotherQuantity -> ANOTHER_QUANTITY
    }
    it.copy(content = it.content.copy(picked = choice))
  }

  override fun AddRefillContent.following(stock: Stock) = copy(stock = stock)

  override fun submissionOf(form: StockFormUiState.Form<AddRefillContent>): StockSubmission {
    val after = form.afterRefill ?: return QuantityRefused
    return StockSubmission.Write(refillAdded(form.medication, after.level)) {
      store.stocks.addRefill(route.medicationId, after.quantity)
    }
  }

  private fun refillAdded(medication: Medication, level: StockLevel): StockNotice =
    if (route.openedFromToday) {
      StockNotice.RefillAddedFromToday(medication, level)
    } else {
      StockNotice.Changed(medication.id, StockChange.RefillAdded, level, medication.unit)
    }

  override suspend fun firstContent(medication: Medication, stock: Stock): AddRefillContent {
    val packSizes = packSizeFinder.find(medication)
    val picked = when (val saved = savedChoice) {
      ANOTHER_QUANTITY -> RefillChoice.AnotherQuantity.takeUnless { packSizes.isEmpty() }
      else -> packSizes.find { it.toDecimalString() == saved }?.let(RefillChoice::Pack)
    }
    return AddRefillContent(stock, packSizes, picked)
  }
}
