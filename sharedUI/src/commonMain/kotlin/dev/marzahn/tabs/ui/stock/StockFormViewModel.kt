package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.StockChangeResult
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.amountInputModeFor

internal sealed interface StockFormUiState<out Content> {
  data object Loading : StockFormUiState<Nothing>

  data object Error : StockFormUiState<Nothing>

  data class Form<out Content>(
    val medication: Medication,
    val content: Content,
    val typed: TypedQuantity,
    val hasError: Boolean = false,
    val isSaving: Boolean = false,
    val isAskingToDiscard: Boolean = false,
  ) : StockFormUiState<Content> {
    val amountInputMode: AmountInputMode get() = amountInputModeFor(medication.form)
    val interceptsBack: Boolean get() = isSaving || !typed.isBlank
  }
}

internal sealed interface StockFormEffect {
  data object SaveFailed : StockFormEffect

  data object FocusError : StockFormEffect
}

internal enum class StockFormExit : StockFormEffect {
  Closed,
  Saved,
  MedicationGone,
}

internal class StockSubmission(
  val savedNotice: StockNotice,
  val write: suspend () -> StockChangeResult,
)

internal abstract class StockFormViewModel<Content>(
  medicationId: Long,
  private val savedState: SavedStateHandle,
  medicationStockReader: MedicationStockReader,
  noticeHolder: StockNoticeHolder,
) : MedicationStockViewModel<StockFormUiState<Content>, StockFormEffect>(
  medicationStockReader.observe(medicationId),
  noticeHolder,
  loading = StockFormUiState.Loading,
  medicationGone = StockFormExit.MedicationGone,
) {
  private val currentForm: StockFormUiState.Form<Content>?
    get() = currentState.value as? StockFormUiState.Form<Content>
  private val editableForm get() = currentForm?.takeUnless { it.isSaving }

  protected abstract fun contentOf(read: MedicationStock.Kept): Content

  protected abstract fun submissionOf(form: StockFormUiState.Form<Content>): StockSubmission?

  fun onTypedChange(change: TypedQuantityChange) {
    val form = editableForm ?: return
    val typed = change(form.typed)
    savedState.typedQuantity = typed
    currentState.value = form.copy(typed = typed, hasError = false)
  }

  fun close() {
    val form = currentForm
    when {
      form?.isSaving == true -> Unit
      form == null || form.typed.isBlank -> send(StockFormExit.Closed)
      else -> currentState.value = form.copy(isAskingToDiscard = true)
    }
  }

  fun keepEditing() {
    currentForm?.let { currentState.value = it.copy(isAskingToDiscard = false) }
  }

  fun discard() {
    keepEditing()
    send(StockFormExit.Closed)
  }

  fun save() {
    val form = editableForm ?: return
    val submission = submissionOf(form)
    if (submission == null) {
      currentState.value = form.copy(hasError = true)
      send(StockFormEffect.FocusError)
    } else {
      currentState.value = form.copy(isSaving = true)
      submit(submission)
    }
  }

  override fun onRead(read: MedicationStock.Kept) {
    val content = contentOf(read)
    currentState.value = currentForm?.copy(medication = read.medication, content = content)
      ?: StockFormUiState.Form(read.medication, content, savedState.typedQuantity)
  }

  private fun submit(submission: StockSubmission) = change(
    change = submission.write,
    onSaved = { leave(submission.savedNotice, StockFormExit.Saved) },
    onFailure = {
      currentForm?.let { currentState.value = it.copy(isSaving = false) }
      send(StockFormEffect.SaveFailed)
    },
  )
}
