package dev.marzahn.tabs.ui.stock

import dev.marzahn.tabs.logic.catalogue.Catalogue
import dev.marzahn.tabs.logic.catalogue.CatalogueEntry
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.stock.StockQuantity
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.addmedication.AmountFraction
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

internal class StockTestHarness {
  private val scheduleDao = InMemoryScheduleDao()
  private val medicationDao = InMemoryMedicationDao(scheduleDao)
  private val transactionRunner = InMemoryTransactionRunner(medicationDao, scheduleDao)
  private val clock = FakeClock(Instant.parse("2026-12-14T09:00:00Z"))
  val timeZoneProvider = TimeZoneProvider { TimeZone.UTC }
  val stockDao = InMemoryStockDao()
  val notices = StockNoticeHolder()
  val medications = MedicationRepository(
    medicationDao = medicationDao,
    stockDao = stockDao,
    scheduleVersioning = ScheduleVersioning(scheduleDao),
    intakeDao = InMemoryIntakeDao(),
    transactionRunner = transactionRunner,
    reminderScheduler = FakeReminderScheduler(),
    clock = clock,
  )
  val stocks = StockRepository(medicationDao, stockDao, transactionRunner, clock)
  val reader = MedicationStockReader(medications, stocks)

  suspend fun addExamplin(): Medication = addTablets("Examplin")

  suspend fun addExamplinWithStock(count: String = "10"): Medication = addTabletsWithStock("Examplin", count)

  suspend fun addTabletsWithStock(name: String, count: String): Medication =
    addTablets(name).also { stocks.setCount(it.id, quantity(count)) }

  private suspend fun addTablets(name: String): Medication =
    medications.add(
      Medication(
        name = name,
        strength = "10 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )
}

internal fun quantity(text: String): StockQuantity = StockQuantity.of(Amount.parse(text))

internal fun catalogueWithPacksOf(vararg packSizes: String) = Catalogue(
  listOf(CatalogueEntry("Examplin", "10 mg", MedicationForm.Tablet, packSizes.toList())),
)

internal fun StockFormViewModel<*>.type(text: String) = onTypedChange { it.copy(text = text) }

internal fun StockFormViewModel<*>.toggle(fraction: AmountFraction) = onTypedChange { it.toggling(fraction) }

@OptIn(ExperimentalCoroutinesApi::class)
internal fun <Effect> TestScope.collectEffects(
  viewModel: MedicationStockViewModel<*, out Effect>,
): List<Effect> {
  val effects = mutableListOf<Effect>()
  backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }
  return effects
}
