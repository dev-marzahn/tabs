package dev.marzahn.tabs.logic.backup

import androidx.room.Room
import androidx.room.RoomDatabase
import dev.marzahn.tabs.logic.database.IntakeEntity
import dev.marzahn.tabs.logic.database.MedicationEntity
import dev.marzahn.tabs.logic.database.ScheduleWithTimes
import dev.marzahn.tabs.logic.database.StockWithChanges
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.quantity
import dev.marzahn.tabs.logic.test.LogicFixture
import dev.marzahn.tabs.logic.test.createInMemoryTabsDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import kotlin.test.assertIs
import kotlin.time.Instant

internal const val PASSWORD = "correct horse"
internal val savedAt = Instant.parse("2026-12-14T12:00:00Z")

internal data class Records(
  val medications: List<MedicationEntity>,
  val schedules: List<ScheduleWithTimes>,
  val intakes: List<IntakeEntity>,
  val stocks: List<StockWithChanges>,
)

internal suspend fun TabsDatabase.records() =
  Records(medicationDao().getAll(), scheduleDao().getAll(), intakeDao().getAll(), stockDao().observeAll().first())

internal fun databaseBuilderAt(path: String): RoomDatabase.Builder<TabsDatabase> = Room.databaseBuilder(path)

internal class FakeReminderReset : ReminderReset {
  override val restoreWithUnsetReminders = MutableStateFlow<Int?>(null)
  var canSetReminders = true
  var latestPassedDoses: PassedDoses? = null
  override var lastRestoreId = 0
    private set

  override suspend fun resetAfter(
    passedDoses: PassedDoses,
    replaceData: suspend (restoreId: Int) -> Unit,
  ): Boolean {
    lastRestoreId += 1
    latestPassedDoses = passedDoses
    replaceData(lastRestoreId)
    if (!canSetReminders) restoreWithUnsetReminders.value = lastRestoreId
    return canSetReminders
  }
}

internal class BackupHarness(val database: TabsDatabase = createInMemoryTabsDatabase()) {
  val temporaryDirectory: File = Files.createTempDirectory("tabs-backup-test").toFile()
  val reminders = FakeReminderReset()
  val failures = failuresAfterAStart()
  private val stagingDirectory = File(temporaryDirectory, "staging")
  val logic = LogicFixture(database, savedAt)
  val staging = stagingWith(::databaseBuilderAt)
  val backups = backupsWith(staging)

  val stagedFiles: List<String>
    get() = stagingDirectory.list().orEmpty().toList()

  fun stagingWith(databaseBuilder: (path: String) -> RoomDatabase.Builder<TabsDatabase>) =
    BackupStaging(stagingDirectory, databaseBuilder)

  fun backupsWith(staging: BackupStaging, failures: FileRestoreFailures = this.failures) =
    StagedBackupFiles(database, logic.clock, staging, reminders, logic.screenWrites, failures)

  fun failuresAfterAStart() = FileRestoreFailures(temporaryDirectory)

  suspend fun save(password: String? = null): ByteArray =
    ByteArrayOutputStream().also { backups.create(password) { it } }.toByteArray()

  suspend fun open(file: ByteArray, password: String? = null): BackupOpenResult =
    backups.open({ ByteArrayInputStream(file) }, password)

  suspend fun openedRecords(opened: OpenedBackup): Records {
    val copy = buildTabsDatabase(databaseBuilderAt(opened.databasePath))
    return try {
      copy.records()
    } finally {
      copy.close()
    }
  }

  suspend fun recordEveryKindOfRecord() {
    logic.clock.current = Instant.parse("2026-12-10T07:00:00Z")
    val examplin = logic.schedules.addMedicationWithSchedule(
      medication = Medication(name = "Examplin", strength = "50 mg", form = MedicationForm.Tablet, unit = "tablet"),
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 10),
    )
    val placebrin = logic.medications.add(Medication(name = "Placebrin", form = MedicationForm.Liquid, unit = "ml"))
    logic.stocks.setCount(examplin.medication.id, quantity("10"))
    logic.stocks.addRefill(examplin.medication.id, Amount.parse("28"))
    logic.stocks.setLowStockSettings(
      examplin.medication.id,
      LowStockSettings(warningPeriodDays = 30, warningCount = Amount.parse("12.5")),
    )
    logic.stocks.setCount(placebrin.id, quantity("150.5"))
    logic.medications.archive(placebrin.id)
    val samplex = logic.medications.add(
      Medication(name = "Samplex", form = MedicationForm.Capsule, unit = "capsule", isAsNeeded = true),
    )

    val answeredAt = Instant.parse("2026-12-11T09:00:00Z")
    logic.clock.current = answeredAt
    val medicationId = examplin.medication.id
    fun doseAt(hour: Int) = DoseRef(examplin.schedule.id, LocalDateTime(2026, 12, 10, hour, 0))
    logic.intakes.recordTakenForDose(
      dose = doseAt(hour = 8),
      medicationId = medicationId,
      amount = Amount.parse("0.5"),
      takenAt = answeredAt,
      recordedAt = answeredAt,
    )
    logic.intakes.record(
      Intake.Skipped(medicationId = medicationId, dose = doseAt(hour = 20), skippedAt = answeredAt),
    )
    logic.unscheduled.record(
      samplex.id,
      UnscheduledIntakeEntry(Amount.parse("2"), takenAt = answeredAt, recordedAt = answeredAt, TimeZone.UTC),
    )
    logic.schedules.edit(
      scheduleId = examplin.schedule.id,
      times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1.25"))),
      dayPattern = DayPattern.EveryNDays(2),
      startDate = LocalDate(2026, 12, 10),
    )
    logic.clock.current = savedAt
  }

  suspend fun recordUnscheduledIntakes(count: Int) {
    val latest = database.intakeDao().getAll().first { it.dose == null }
    repeat(count) { database.intakeDao().insert(latest.copy(id = 0)) }
  }
}

internal fun withBackupHarness(
  database: TabsDatabase = createInMemoryTabsDatabase(),
  block: suspend BackupHarness.() -> Unit,
) = runBlocking {
  val harness = BackupHarness(database)
  try {
    harness.recordEveryKindOfRecord()
    harness.block()
  } finally {
    harness.database.close()
    harness.temporaryDirectory.deleteRecursively()
  }
}

internal fun BackupOpenResult.opened(): OpenedBackup = assertIs<BackupOpenResult.Opened>(this).backup
