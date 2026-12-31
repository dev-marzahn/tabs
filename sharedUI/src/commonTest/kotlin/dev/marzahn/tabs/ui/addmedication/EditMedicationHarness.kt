package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationEditor
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.stock.StockRepository
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryStockDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

internal class EditMedicationHarness(now: Instant, failReadOnGetById: Boolean = false) {
  val clock = FakeClock(now)
  val reminderScheduler = FakeReminderScheduler()
  val stockDao = InMemoryStockDao()
  val editNoticeHolder = EditMedicationNoticeHolder()
  private val scheduleDao = InMemoryScheduleDao()
  private val storedMedications = InMemoryMedicationDao(scheduleDao)
  private val medicationDao = if (failReadOnGetById) UnreadableMedicationDao(storedMedications) else storedMedications
  private val intakeDao = InMemoryIntakeDao()
  private val transactions = InMemoryTransactionRunner(storedMedications, scheduleDao)
  private val timeZoneProvider = TimeZoneProvider { TimeZone.of("Europe/London") }
  private val versioning = ScheduleVersioning(scheduleDao)

  val scheduleRepository = ScheduleRepository(
    scheduleDao, versioning, medicationDao, transactions, reminderScheduler, clock, timeZoneProvider,
  )
  val medicationRepository = MedicationRepository(
    medicationDao, stockDao, versioning, intakeDao, transactions, reminderScheduler, clock,
  )
  val intakeRepository = IntakeRepository(
    transactions, intakeDao, scheduleDao, reminderScheduler, clock, timeZoneProvider,
  )
  val stockRepository = StockRepository(medicationDao, stockDao, transactions, clock)
  private val medicationEditor = MedicationEditor(
    medicationDao,
    stockDao,
    scheduleDao,
    {},
    versioning,
    intakeDao,
    transactions,
    reminderScheduler,
    clock,
    timeZoneProvider,
  )
  private val doses = Doses(medicationRepository, scheduleRepository, intakeRepository, clock, timeZoneProvider)

  fun createViewModel(medicationId: Long): EditMedicationViewModel = EditMedicationViewModel(
    medicationId = medicationId,
    medicationRepository = medicationRepository,
    scheduleRepository = scheduleRepository,
    medicationEditor = medicationEditor,
    stockRepository = stockRepository,
    doses = doses,
    clock = clock,
    timeZoneProvider = timeZoneProvider,
    editNoticeHolder = editNoticeHolder,
  )
}

private class UnreadableMedicationDao(stored: MedicationDao) : MedicationDao by stored {
  override suspend fun getById(id: Long) = error("read failure")
}
