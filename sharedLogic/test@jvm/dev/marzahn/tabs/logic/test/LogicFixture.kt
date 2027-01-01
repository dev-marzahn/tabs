package dev.marzahn.tabs.logic.test

import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.ScreenWrites
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.TransactionRunner
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationEditor
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.logic.stock.LowStocks
import dev.marzahn.tabs.logic.stock.StockRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

internal class LogicFixture(db: TabsDatabase, now: Instant) {
  val clock = FakeClock(now)
  val scheduler = FakeReminderScheduler()
  var shownRemindersRefreshes = 0
    private set
  val scheduleDao = db.scheduleDao()
  var timeZone: TimeZone = TimeZone.UTC
  private val timeZoneProvider = TimeZoneProvider { timeZone }
  var onCommitted: () -> Unit = {}
  private val room = RoomTransactionRunner(db)
  private val reportingCommits = object : TransactionRunner {
    override suspend fun <T> runInTransaction(block: suspend () -> T): T =
      room.runInTransaction(block).also { onCommitted() }
  }
  val screenWrites = ScreenWrites(reportingCommits, lastRestoreId = 0)
  private val transactions: TransactionRunner = screenWrites
  private val versioning = ScheduleVersioning(scheduleDao)
  val medications =
    MedicationRepository(db.medicationDao(), db.stockDao(), versioning, db.intakeDao(), transactions, scheduler, clock)
  val schedules = ScheduleRepository(
    scheduleDao,
    versioning,
    db.medicationDao(),
    transactions,
    scheduler,
    clock,
    timeZoneProvider,
  )
  val editor = MedicationEditor(
    db.medicationDao(),
    db.stockDao(),
    scheduleDao,
    { shownRemindersRefreshes += 1 },
    versioning,
    db.intakeDao(),
    transactions,
    scheduler,
    clock,
    timeZoneProvider,
  )
  val intakes = IntakeRepository(transactions, db.intakeDao(), scheduleDao, scheduler, clock, timeZoneProvider)
  val unscheduled =
    UnscheduledIntakeRepository(db.intakeDao(), db.medicationDao(), transactions, clock, timeZoneProvider)
  val stocks = StockRepository(db.medicationDao(), db.stockDao(), transactions, clock)
  val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
  private val minutesTicked = MutableStateFlow(0)
  val lowStocks = LowStocks(doses, stocks, room, { minutesTicked.map { } }, timeZoneProvider)
  val history = History(doses, medications, intakes, unscheduled, clock, timeZoneProvider)

  fun tickMinute() {
    minutesTicked.value += 1
  }
}

internal fun withLogicFixture(now: Instant, block: suspend LogicFixture.() -> Unit) = runBlocking {
  val db = createInMemoryTabsDatabase()
  try {
    LogicFixture(db, now).block()
  } finally {
    db.close()
  }
}
