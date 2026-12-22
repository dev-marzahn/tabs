package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.StockLevel
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.amountInputModeFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

private const val TEXT_KEY = "stock-count-text"
private const val FRACTION_KEY = "stock-count-fraction"

internal data class StockCountEntry(
  val text: String = "",
  val fraction: AmountFraction? = null,
) {
  val isBlank: Boolean get() = text.isEmpty() && fraction == null
}

internal sealed interface StockCountUiState {
  data object Loading : StockCountUiState

  data object Error : StockCountUiState

  data class Form(
    val medication: Medication,
    val currentLevel: StockLevel?,
    val entry: StockCountEntry,
    val hasError: Boolean = false,
    val isSaving: Boolean = false,
    val isAskingToDiscard: Boolean = false,
  ) : StockCountUiState {
    val amountInputMode: AmountInputMode get() = amountInputModeFor(medication.form)
    val interceptsBack: Boolean get() = isSaving || !entry.isBlank
  }
}

internal enum class StockCountEffect {
  Saved,
  Closed,
  MedicationGone,
  SaveFailed,
  FocusCount,
}

internal class StockCountViewModel(
  private val medicationId: Long,
  private val savedState: SavedStateHandle,
  private val stockRepository: StockRepository,
  medicationStockReader: MedicationStockReader,
  noticeHolder: StockNoticeHolder,
) : MedicationStockViewModel<StockCountUiState, StockCountEffect>(
  medicationStockReader.observe(medicationId),
  noticeHolder,
  loading = StockCountUiState.Loading,
  medicationGone = StockCountEffect.MedicationGone,
) {
  init {
    follow(failed = StockCountUiState.Error)
  }

  fun onTextChange(text: String) = changeEntry { it.copy(text = text) }

  fun onFractionToggle(fraction: AmountFraction) = changeEntry {
    it.copy(fraction = fraction.takeUnless { toggled -> toggled == it.fraction })
  }

  fun close() {
    val form = currentState.value as? StockCountUiState.Form
    when {
      form?.isSaving == true -> Unit
      form == null || form.entry.isBlank -> send(StockCountEffect.Closed)
      else -> currentState.value = form.copy(isAskingToDiscard = true)
    }
  }

  fun keepEditing() = currentState.updateForm { it.copy(isAskingToDiscard = false) }

  fun discard() {
    keepEditing()
    send(StockCountEffect.Closed)
  }

  fun save() {
    val form = currentState.value as? StockCountUiState.Form ?: return
    if (form.isSaving) return
    val count = parseStockCount(form.entry.text, form.entry.fraction, form.amountInputMode)
    if (count == null) {
      currentState.value = form.copy(hasError = true)
      send(StockCountEffect.FocusCount)
    } else {
      save(form, count)
    }
  }

  private fun save(form: StockCountUiState.Form, count: StockQuantity) {
    currentState.value = form.copy(isSaving = true)
    change(
      change = { stockRepository.setCount(medicationId, count) },
      onSaved = {
        val level = if (count == StockQuantity.ZERO) StockLevel.NoneLeft else StockLevel.Left(count)
        leave(StockNotice.CountSaved(level, form.medication.unit), StockCountEffect.Saved)
      },
      onFailure = {
        currentState.updateForm { it.copy(isSaving = false) }
        send(StockCountEffect.SaveFailed)
      },
    )
  }

  override fun onRead(read: MedicationStock.Kept) = currentState.update { current ->
    val level = read.stock?.level
    (current as? StockCountUiState.Form)?.copy(medication = read.medication, currentLevel = level)
      ?: StockCountUiState.Form(read.medication, level, savedState.restoreEntry())
  }

  private fun changeEntry(change: (StockCountEntry) -> StockCountEntry) {
    currentState.updateForm { form ->
      if (form.isSaving) form else form.copy(entry = change(form.entry), hasError = false)
    }
    (currentState.value as? StockCountUiState.Form)?.let { savedState.save(it.entry) }
  }
}

private fun SavedStateHandle.restoreEntry() = StockCountEntry(
  text = get<String>(TEXT_KEY).orEmpty(),
  fraction = get<String>(FRACTION_KEY)?.let(AmountFraction::valueOf),
)

private fun SavedStateHandle.save(entry: StockCountEntry) {
  set(TEXT_KEY, entry.text)
  set(FRACTION_KEY, entry.fraction?.name)
}

private fun MutableStateFlow<StockCountUiState>.updateForm(
  transform: (StockCountUiState.Form) -> StockCountUiState.Form,
) = update { if (it is StockCountUiState.Form) transform(it) else it }
