package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.StartedStockChangeResult
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.amountInputModeFor

internal interface StockFormContent {
  val isBlank: Boolean get() = true
}

internal sealed interface StockFormUiState<out Content : StockFormContent> {
  data object Loading : StockFormUiState<Nothing>

  data object Error : StockFormUiState<Nothing>

  data class Form<out Content : StockFormContent>(
    val medication: Medication,
    val content: Content,
    val typed: TypedQuantity,
    val hasError: Boolean = false,
    val isSaving: Boolean = false,
    val isAskingToDiscard: Boolean = false,
  ) : StockFormUiState<Content> {
    val amountInputMode: AmountInputMode get() = amountInputModeFor(medication.form)
    val isBlank: Boolean get() = typed.isBlank && content.isBlank
    val interceptsBack: Boolean get() = isSaving || !isBlank
  }
}

internal sealed interface StockFormEffect {
  data object SaveFailed : StockFormEffect

  data object FocusError : StockFormEffect
}

internal enum class StockFormExit : StockFormEffect {
  Closed,
  Saved,
  StockStopped,
  MedicationGone,
}

internal class StockSubmission(
  val savedNotice: StockNotice,
  val write: suspend () -> StartedStockChangeResult,
)

internal abstract class StockFormViewModel<Content : StockFormContent>(
  medicationId: Long,
  protected val savedState: SavedStateHandle,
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

  protected abstract suspend fun contentOf(read: MedicationStock.Kept, shown: Content?): Content?

  protected abstract fun submissionOf(form: StockFormUiState.Form<Content>): StockSubmission?

  fun onTypedChange(change: TypedQuantityChange) = edit { form ->
    val typed = change(form.typed)
    savedState.typedQuantity = typed
    form.copy(typed = typed)
  }

  fun close() {
    val form = currentForm
    when {
      form?.isSaving == true -> Unit
      form == null || form.isBlank -> send(StockFormExit.Closed)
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

  protected fun edit(change: (StockFormUiState.Form<Content>) -> StockFormUiState.Form<Content>) {
    editableForm?.let { currentState.value = change(it).copy(hasError = false) }
  }

  override suspend fun onRead(read: MedicationStock.Kept) {
    val content = contentOf(read, currentForm?.content) ?: return leaveWithoutStock()
    currentState.value = currentForm?.copy(medication = read.medication, content = content)
      ?: StockFormUiState.Form(read.medication, content, savedState.typedQuantity)
  }

  override fun leaveWithoutStock() = send(StockFormExit.StockStopped)

  private fun submit(submission: StockSubmission) = change(
    change = submission.write,
    onSaved = { leave(submission.savedNotice, StockFormExit.Saved) },
    onFailure = {
      currentForm?.let { currentState.value = it.copy(isSaving = false) }
      send(StockFormEffect.SaveFailed)
    },
  )
}
