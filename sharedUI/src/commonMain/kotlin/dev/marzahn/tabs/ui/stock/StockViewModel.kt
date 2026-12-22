package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime

internal enum class StockStopping {
  NotAsked,
  Confirming,
  Running,
}

internal sealed interface StockUiState {
  data object Loading : StockUiState

  data object Error : StockUiState

  data class Content(
    val medication: Medication,
    val stock: Stock,
    val countedAt: LocalDateTime,
    val stopping: StockStopping = StockStopping.NotAsked,
  ) : StockUiState
}

internal enum class StockEffect {
  StockGone,
  MedicationGone,
  StopFailed,
}

internal class StockViewModel(
  private val medicationId: Long,
  private val stockRepository: StockRepository,
  private val timeZoneProvider: TimeZoneProvider,
  medicationStockReader: MedicationStockReader,
  noticeHolder: StockNoticeHolder,
) : MedicationStockViewModel<StockUiState, StockEffect>(
  medicationStockReader.observe(medicationId),
  noticeHolder,
  loading = StockUiState.Loading,
  medicationGone = StockEffect.MedicationGone,
) {
  init {
    follow(failed = StockUiState.Error)
  }

  fun askToStop() = currentState.updateContent {
    if (it.stopping == StockStopping.NotAsked) it.copy(stopping = StockStopping.Confirming) else it
  }

  fun keepStock() = currentState.updateContent {
    if (it.stopping == StockStopping.Confirming) it.copy(stopping = StockStopping.NotAsked) else it
  }

  fun stopKeepingStock() {
    val content = currentState.value as? StockUiState.Content ?: return
    if (content.stopping != StockStopping.Confirming) return
    currentState.value = content.copy(stopping = StockStopping.Running)
    change(
      change = { stockRepository.stop(medicationId) },
      onSaved = { leave(StockNotice.Stopped(content.medication.name), StockEffect.StockGone) },
      onFailure = {
        currentState.updateContent { it.copy(stopping = StockStopping.NotAsked) }
        send(StockEffect.StopFailed)
      },
    )
  }

  override fun onRead(read: MedicationStock.Kept) {
    if (read.stock == null) {
      send(StockEffect.StockGone)
      return
    }
    currentState.update { current ->
      StockUiState.Content(
        medication = read.medication,
        stock = read.stock,
        countedAt = read.stock.countedAt.toLocalDateTime(timeZoneProvider.current()),
        stopping = (current as? StockUiState.Content)?.stopping ?: StockStopping.NotAsked,
      )
    }
  }
}

private fun MutableStateFlow<StockUiState>.updateContent(
  transform: (StockUiState.Content) -> StockUiState.Content,
) = update { if (it is StockUiState.Content) transform(it) else it }
