package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.LowStockReason
import dev.marzahn.tabs.logic.stock.Refill
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockChangeResult
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.logic.stock.WatchedStock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime

internal data class AddedRefill(val refill: Refill, val addedAt: LocalDateTime)

internal sealed interface StockStep {
  data object Idle : StockStep

  data object ConfirmingStop : StockStep

  data class ConfirmingRemoval(val added: AddedRefill) : StockStep

  data object Changing : StockStep
}

internal sealed interface StockUiState {
  data object Loading : StockUiState

  data object Error : StockUiState

  data class Content(
    val medication: Medication,
    val stock: Stock,
    val countedAt: LocalDateTime,
    val refillsNewestFirst: List<AddedRefill>,
    val lowReason: LowStockReason?,
    val step: StockStep = StockStep.Idle,
  ) : StockUiState {
    val canChange: Boolean get() = step != StockStep.Changing
  }
}

internal enum class StockEffect {
  StockGone,
  MedicationGone,
  StopFailed,
  RemovalFailed,
}

internal class StockViewModel(
  private val medicationId: Long,
  private val stockRepository: StockRepository,
  private val timeZoneProvider: TimeZoneProvider,
  medicationStockReader: MedicationStockReader,
  noticeHolder: StockNoticeHolder,
) : MedicationStockViewModel<WatchedStock, StockUiState, StockEffect>(
  medicationStockReader.observeWatched(medicationId),
  noticeHolder,
  loading = StockUiState.Loading,
  failed = StockUiState.Error,
  medicationGone = StockEffect.MedicationGone,
) {
  init {
    follow()
  }

  fun askToStop() = ask(StockStep.ConfirmingStop)

  fun askToRemove(added: AddedRefill) = ask(StockStep.ConfirmingRemoval(added))

  fun cancel() = currentState.updateContent { if (it.canChange) it.copy(step = StockStep.Idle) else it }

  fun confirm() {
    val content = currentState.value as? StockUiState.Content ?: return
    when (val step = content.step) {
      StockStep.ConfirmingStop -> stop(content.medication)
      is StockStep.ConfirmingRemoval -> remove(step.added.refill, content)
      StockStep.Idle, StockStep.Changing -> Unit
    }
  }

  override suspend fun onRead(read: MedicationStock.Kept<WatchedStock>) {
    val (stock, lowReason) = read.stock ?: return leaveWithoutStock()
    val timeZone = timeZoneProvider.current()
    val refills = stock.refillsNewestFirst.map { AddedRefill(it, it.addedAt.toLocalDateTime(timeZone)) }
    currentState.update { current ->
      StockUiState.Content(
        medication = read.medication,
        stock = stock,
        countedAt = stock.countedAt.toLocalDateTime(timeZone),
        refillsNewestFirst = refills,
        lowReason = lowReason,
        step = (current as? StockUiState.Content)?.step ?: StockStep.Idle,
      )
    }
  }

  override fun leaveWithoutStock() = send(StockEffect.StockGone)

  private fun ask(question: StockStep) = currentState.updateContent {
    if (it.step == StockStep.Idle) it.copy(step = question) else it
  }

  private fun stop(medication: Medication) = write(
    write = { stockRepository.stop(medicationId) },
    failed = StockEffect.StopFailed,
    onSaved = { leave(StockNotice.Stopped(medicationId, medication.name), StockEffect.StockGone) },
  )

  private fun remove(refill: Refill, content: StockUiState.Content) = write(
    write = { stockRepository.removeRefill(medicationId, refill.id) },
    failed = StockEffect.RemovalFailed,
    onSaved = {
      endChange()
      val levelAfter = content.stock.levelWithout(refill)
      post(StockNotice.Changed(medicationId, StockChange.RefillRemoved, levelAfter, content.medication.unit))
    },
  )

  private fun write(write: suspend () -> StockChangeResult, failed: StockEffect, onSaved: () -> Unit) {
    currentState.updateContent { it.copy(step = StockStep.Changing) }
    change(write, onSaved) {
      endChange()
      send(failed)
    }
  }

  private fun endChange() {
    currentState.updateContent { it.copy(step = StockStep.Idle) }
    followAgain()
  }
}

private fun MutableStateFlow<StockUiState>.updateContent(
  transform: (StockUiState.Content) -> StockUiState.Content,
) = update { if (it is StockUiState.Content) transform(it) else it }
