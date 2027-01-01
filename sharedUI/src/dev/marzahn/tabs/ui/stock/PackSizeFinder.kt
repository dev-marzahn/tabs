package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.catalogue.Catalogue
import dev.marzahn.tabs.logic.catalogue.packSizesFor
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.common.runCatchingNonCancellation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class PackSizeFinder(
  private val catalogue: Lazy<Catalogue>,
  private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
  suspend fun find(medication: Medication): List<Amount> =
    runCatchingNonCancellation { withContext(dispatcher) { catalogue.value.packSizesFor(medication) } }
      .getOrDefault(emptyList())
}
