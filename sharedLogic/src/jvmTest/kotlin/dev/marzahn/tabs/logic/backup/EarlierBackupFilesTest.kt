package dev.marzahn.tabs.logic.backup

import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.Schedule
import dev.marzahn.tabs.logic.model.ScheduleClosed
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.stock.LowStockSettings
import dev.marzahn.tabs.logic.stock.Refill
import dev.marzahn.tabs.logic.stock.Stock
import dev.marzahn.tabs.logic.stock.left
import dev.marzahn.tabs.logic.stock.quantity
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class EarlierBackupFilesTest {
  private val addedAt = Instant.parse("2026-12-10T07:00:00Z")
  private val answeredAt = Instant.parse("2026-12-11T09:00:00Z")
  private val editedAt = Instant.parse("2026-12-11T09:01:00Z")

  private val medications = setOf(
    Medication(id = 1, name = "Examplin", strength = "50 mg", form = MedicationForm.Tablet, unit = "tablet"),
    Medication(id = 2, name = "Placebrin", form = MedicationForm.Liquid, unit = "ml", archivedAt = addedAt),
    Medication(id = 3, name = "Samplex", form = MedicationForm.Capsule, unit = "capsule", isAsNeeded = true),
  )

  private val schedules = setOf(
    Schedule(
      id = 1,
      medicationId = 1,
      times = listOf(
        ScheduleTime(LocalTime(8, 0), Amount.parse("0.5")),
        ScheduleTime(LocalTime(20, 0), Amount.parse("1")),
      ),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 10),
      effectiveFrom = addedAt,
      closed = ScheduleClosed.ByEdit(editedAt),
    ),
    Schedule(
      id = 2,
      medicationId = 1,
      times = listOf(ScheduleTime(LocalTime(9, 0), Amount.parse("1.25"))),
      dayPattern = DayPattern.EveryNDays(2),
      startDate = LocalDate(2026, 12, 10),
      effectiveFrom = editedAt,
      patternAnchorDate = LocalDate(2026, 12, 11),
    ),
  )

  private val intakes = setOf(
    Intake.Taken(
      id = 1,
      medicationId = 1,
      dose = DoseRef(1, LocalDateTime(2026, 12, 10, 8, 0)),
      takenAt = answeredAt,
      amount = Amount.parse("0.5"),
      recordedAt = answeredAt,
    ),
    Intake.Skipped(
      id = 2,
      medicationId = 1,
      dose = DoseRef(1, LocalDateTime(2026, 12, 10, 20, 0)),
      skippedAt = answeredAt,
    ),
    Intake.Taken(
      id = 3,
      medicationId = 3,
      dose = null,
      takenAt = answeredAt,
      amount = Amount.parse("2"),
      recordedAt = answeredAt,
    ),
  )

  private val stocks = mapOf(
    1L to Stock(
      level = left("37.5"),
      count = quantity("10"),
      countedAt = addedAt,
      refillsNewestFirst = listOf(Refill(id = 1, quantity = Amount.parse("28"), addedAt = addedAt)),
      lowStockSettings = LowStockSettings(warningPeriodDays = 7, warningCount = null),
    ),
    2L to Stock(
      level = left("150.5"),
      count = quantity("150.5"),
      countedAt = addedAt,
      refillsNewestFirst = emptyList(),
      lowStockSettings = LowStockSettings(warningPeriodDays = 7, warningCount = null),
    ),
  )

  @Test
  fun filesWrittenWithDatabaseVersion3StillOpenWithEveryRecordAndNoStock() = withBackupHarness {
    assertOpensWithEveryRecord("database3.tabsbackup", password = null, stocks = emptyMap())
    assertOpensWithEveryRecord("database3-password.tabsbackup", PASSWORD, stocks = emptyMap())
  }

  @Test
  fun aFileWrittenWithDatabaseVersion4StillOpensWithEveryRecordItsStockAndTheDefaultWarnings() = withBackupHarness {
    assertOpensWithEveryRecord("database4.tabsbackup", password = null, stocks)
  }

  private suspend fun BackupHarness.assertOpensWithEveryRecord(
    name: String,
    password: String?,
    stocks: Map<Long, Stock>,
  ) {
    val file = checkNotNull(EarlierBackupFilesTest::class.java.getResource("/backup/$name")).readBytes()
    val opened = open(file, password).opened()
    val records = openedRecords(opened)

    assertEquals(savedAt, opened.savedAt)
    assertEquals(medications, records.medications.map { it.toDomain() }.toSet())
    assertEquals(schedules, records.schedules.map { it.toDomain() }.toSet())
    assertEquals(intakes, records.intakes.map { it.toDomain() }.toSet())
    assertEquals(stocks, records.stocks.associate { it.stock.medicationId to it.toDomain() })
  }
}
