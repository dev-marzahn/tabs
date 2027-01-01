package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.logic.stock.WatchedStock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transformWhile

internal sealed interface MedicationStock<out S : Any> {
  data class Kept<out S : Any>(val medication: Medication, val stock: S?) : MedicationStock<S>

  data object MedicationGone : MedicationStock<Nothing>
}

internal typealias KeptStock = MedicationStock.Kept<Stock>

internal class MedicationStockReader(
  private val medicationRepository: MedicationRepository,
  private val stockRepository: StockRepository,
  private val lowStocks: LowStocks,
) {
  fun observe(medicationId: Long): Flow<MedicationStock<Stock>> =
    observeWith(medicationId, stockRepository.observe(medicationId))

  fun observeWatched(medicationId: Long): Flow<MedicationStock<WatchedStock>> =
    observeWith(medicationId, lowStocks.observeStockOf(medicationId))

  private fun <S : Any> observeWith(medicationId: Long, stock: Flow<S?>): Flow<MedicationStock<S>> =
    combine(medicationRepository.observeActive(), stock) { medications, kept ->
      medications.firstOrNull { it.id == medicationId }
        ?.let { MedicationStock.Kept(it, kept) }
        ?: MedicationStock.MedicationGone
    }.transformWhile {
      emit(it)
      it != MedicationStock.MedicationGone
    }
}
