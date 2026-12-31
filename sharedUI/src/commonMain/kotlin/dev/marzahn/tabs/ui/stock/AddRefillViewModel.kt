package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.addmedication.parseAmount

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
  override val isBlank: Boolean get() = picked == null
  val choice: RefillChoice? get() = if (packSizes.isEmpty()) RefillChoice.AnotherQuantity else picked
}

internal data class RefillPreview(val quantity: Amount, val level: StockLevel)

internal val StockFormUiState.Form<AddRefillContent>.afterRefill: RefillPreview?
  get() {
    val quantity = when (val choice = content.choice) {
      is RefillChoice.Pack -> choice.size
      RefillChoice.AnotherQuantity -> parseAmount(typed.text, typed.fraction, amountInputMode)
      null -> null
    }
    return quantity?.let { RefillPreview(it, content.stock.levelAfterRefill(it)) }
  }

internal class AddRefillViewModel(
  private val medicationId: Long,
  savedState: SavedStateHandle,
  private val packSizeFinder: PackSizeFinder,
  private val stockRepository: StockRepository,
  medicationStockReader: MedicationStockReader,
  noticeHolder: StockNoticeHolder,
) : StockFormViewModel<AddRefillContent>(medicationId, savedState, medicationStockReader, noticeHolder) {
  private var savedChoice: String?
    get() = savedState[CHOICE_KEY]
    set(value) {
      savedState[CHOICE_KEY] = value
    }

  init {
    follow(failed = StockFormUiState.Error)
  }

  fun onChoose(choice: RefillChoice) = edit {
    savedChoice = when (choice) {
      is RefillChoice.Pack -> choice.size.toDecimalString()
      RefillChoice.AnotherQuantity -> ANOTHER_QUANTITY
    }
    it.copy(content = it.content.copy(picked = choice))
  }

  override suspend fun contentOf(read: MedicationStock.Kept, shown: AddRefillContent?): AddRefillContent? {
    val stock = read.stock ?: return null
    return shown?.copy(stock = stock) ?: firstContent(read.medication, stock)
  }

  override fun submissionOf(form: StockFormUiState.Form<AddRefillContent>): StockSubmission? {
    val after = form.afterRefill ?: return null
    val added = StockNotice.Changed(medicationId, StockChange.RefillAdded, after.level, form.medication.unit)
    return StockSubmission(added) { stockRepository.addRefill(medicationId, after.quantity) }
  }

  override fun leaveWithoutStock() = leave(StockNotice.RefillNotAdded(medicationId), StockFormExit.StockStopped)

  private suspend fun firstContent(medication: Medication, stock: Stock): AddRefillContent {
    val packSizes = packSizeFinder.find(medication)
    val picked = when (val saved = savedChoice) {
      ANOTHER_QUANTITY -> RefillChoice.AnotherQuantity.takeUnless { packSizes.isEmpty() }
      else -> packSizes.find { it.toDecimalString() == saved }?.let(RefillChoice::Pack)
    }
    return AddRefillContent(stock, packSizes, picked)
  }
}
