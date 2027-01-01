package dev.marzahn.tabs.ui.addmedication

import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.test.FakeReminderScheduler
import dev.marzahn.tabs.ui.test.InMemoryIntakeDao
import dev.marzahn.tabs.ui.test.InMemoryMedicationDao
import dev.marzahn.tabs.ui.test.InMemoryScheduleDao
import dev.marzahn.tabs.ui.test.InMemoryTransactionRunner
import dev.marzahn.tabs.ui.test.NoStockDao
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

internal class AddMedicationHarness {
  val scheduleDao = InMemoryScheduleDao()
  val reminderScheduler = FakeReminderScheduler()
  val savedNoticeHolder = SavedMedicationNoticeHolder()
  private val medicationDao = InMemoryMedicationDao(scheduleDao)
  private val intakeDao = InMemoryIntakeDao()
  private val transactions = InMemoryTransactionRunner(medicationDao, scheduleDao)
  private val clock = FakeClock(Instant.parse("2026-12-15T10:00:00Z"))
  private val timeZoneProvider = TimeZoneProvider { TimeZone.of("Europe/London") }
  private val versioning = ScheduleVersioning(scheduleDao)

  val scheduleRepository = ScheduleRepository(
    scheduleDao,
    versioning,
    medicationDao,
    transactions,
    reminderScheduler,
    clock,
    timeZoneProvider,
  )
  val medicationRepository = MedicationRepository(
    medicationDao,
    NoStockDao,
    versioning,
    intakeDao,
    transactions,
    reminderScheduler,
    clock,
  )
  val viewModel = AddMedicationViewModel(
    medicationRepository = medicationRepository,
    scheduleRepository = scheduleRepository,
    doses = Doses(
      medicationRepository = medicationRepository,
      scheduleRepository = scheduleRepository,
      intakeRepository = IntakeRepository(
        transactions,
        intakeDao,
        scheduleDao,
        reminderScheduler,
        clock,
        timeZoneProvider,
      ),
      clock = clock,
      timeZoneProvider = timeZoneProvider,
    ),
    clock = clock,
    timeZoneProvider = timeZoneProvider,
    savedNoticeHolder = savedNoticeHolder,
  )
}

internal fun fillValidTablet(viewModel: AddMedicationViewModel) {
  viewModel.onEvent(AddMedicationEvent.NameChanged("Examplin"))
  viewModel.onEvent(AddMedicationEvent.FormSelected(MedicationForm.Tablet))
  viewModel.onEvent(AddMedicationEvent.TimeSelected(0, LocalTime(8, 0)))
  viewModel.onEvent(AddMedicationEvent.AmountChanged(0, "1"))
}
