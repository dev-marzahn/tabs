package dev.marzahn.tabs.ui.stock

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.StartedStockChangeResult
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.ui.addmedication.AmountInputMode
import dev.marzahn.tabs.ui.addmedication.amountInputModeFor
import dev.marzahn.tabs.ui.addmedication.parseAmount
import dev.marzahn.tabs.ui.navigation.EditMedication
import dev.marzahn.tabs.ui.navigation.Medications
import dev.marzahn.tabs.ui.navigation.TabsRoute

internal interface StockFormContent {
  val initialQuantity: TypedQuantity get() = TypedQuantity()
  val isChanged: Boolean get() = false
}

internal enum class StockFormField {
  Days,
  Quantity,
}

internal sealed interface StockFormUiState<out Content : StockFormContent> {
  data object Loading : StockFormUiState<Nothing>

  data object Error : StockFormUiState<Nothing>

  data class Form<out Content : StockFormContent>(
    val medication: Medication,
    val content: Content,
    val typed: TypedQuantity,
    val errors: Set<StockFormField> = emptySet(),
    val isSaving: Boolean = false,
    val isAskingToDiscard: Boolean = false,
  ) : StockFormUiState<Content> {
    val amountInputMode: AmountInputMode get() = amountInputModeFor(medication.form)
    val typedAmount: Amount? get() = parseAmount(typed.text, typed.fraction, amountInputMode)
    val isChanged: Boolean get() = typed != content.initialQuantity || content.isChanged
    val interceptsBack: Boolean get() = isSaving || isChanged
  }
}

internal sealed interface StockFormEffect {
  data object SaveFailed : StockFormEffect

  data class FocusError(val field: StockFormField) : StockFormEffect
}

internal sealed interface StockFormExit : StockFormEffect {
  data object Closed : StockFormExit

  data class To(val screen: TabsRoute) : StockFormExit
}

internal sealed interface StockSubmission {
  class Write(
    val savedNotice: StockNotice,
    val write: suspend () -> StartedStockChangeResult,
  ) : StockSubmission

  class Refused(val errors: Set<StockFormField>) : StockSubmission
}

internal val QuantityRefused = StockSubmission.Refused(setOf(StockFormField.Quantity))

internal abstract class StockFormViewModel<Content : StockFormContent>(
  private val medicationId: Long,
  protected val savedState: SavedStateHandle,
  store: StockFormStore,
) : MedicationStockViewModel<Stock, StockFormUiState<Content>, StockFormEffect>(
  store.reader.observe(medicationId),
  store.notices,
  loading = StockFormUiState.Loading,
  failed = StockFormUiState.Error,
  medicationGone = StockFormExit.To(Medications),
) {
  private val currentForm: StockFormUiState.Form<Content>?
    get() = currentState.value as? StockFormUiState.Form<Content>
  private val editableForm get() = currentForm?.takeUnless { it.isSaving }

  protected abstract suspend fun contentOf(read: KeptStock, shown: Content?): Content?

  protected abstract fun submissionOf(form: StockFormUiState.Form<Content>): StockSubmission

  fun onTypedChange(change: TypedQuantityChange) = edit(StockFormField.Quantity) { form ->
    val typed = change(form.typed)
    savedState.typedQuantity = typed
    form.copy(typed = typed)
  }

  fun close() {
    val form = currentForm
    when {
      form?.isSaving == true -> Unit
      form == null || !form.isChanged -> send(StockFormExit.Closed)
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
    when (val submission = submissionOf(form)) {
      is StockSubmission.Refused -> {
        currentState.value = form.copy(errors = submission.errors)
        send(StockFormEffect.FocusError(submission.errors.min()))
      }
      is StockSubmission.Write -> {
        currentState.value = form.copy(isSaving = true)
        submit(submission)
      }
    }
  }

  protected fun edit(
    field: StockFormField,
    change: (StockFormUiState.Form<Content>) -> StockFormUiState.Form<Content>,
  ) {
    editableForm?.let { currentState.value = change(it).copy(errors = it.errors - field) }
  }

  override suspend fun onRead(read: KeptStock) {
    val content = contentOf(read, currentForm?.content) ?: return leaveWithoutStock()
    currentState.value = currentForm?.copy(medication = read.medication, content = content)
      ?: StockFormUiState.Form(read.medication, content, savedState.typedQuantity ?: content.initialQuantity)
  }

  override fun leaveWithoutStock() = send(StockFormExit.To(EditMedication(medicationId)))

  private fun submit(submission: StockSubmission.Write) = change(
    change = submission.write,
    onSaved = { leave(submission.savedNotice, StockFormExit.To(submission.savedNotice.screen)) },
    onFailure = {
      currentForm?.let { currentState.value = it.copy(isSaving = false) }
      send(StockFormEffect.SaveFailed)
    },
  )
}
