package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.StockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transformWhile

internal sealed interface MedicationStock {
  data class Kept(val medication: Medication, val stock: Stock?) : MedicationStock

  data object MedicationGone : MedicationStock
}

internal class MedicationStockReader(
  private val medicationRepository: MedicationRepository,
  private val stockRepository: StockRepository,
) {
  fun observe(medicationId: Long): Flow<MedicationStock> = combine(
    medicationRepository.observeActive(),
    stockRepository.observe(medicationId),
  ) { medications, stock ->
    medications.firstOrNull { it.id == medicationId }
      ?.let { MedicationStock.Kept(it, stock) }
      ?: MedicationStock.MedicationGone
  }.transformWhile {
    emit(it)
    it != MedicationStock.MedicationGone
  }
}
