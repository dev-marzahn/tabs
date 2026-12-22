package dev.marzahn.tabs.logic.database

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DoseRef
import dev.marzahn.tabs.logic.model.Intake
import kotlinx.datetime.LocalDateTime
import kotlin.time.Instant

enum class IntakeKind {
  Taken,
  Skipped,
}

data class DoseRefColumns(
  @ColumnInfo(name = "schedule_id")
  val scheduleId: Long,
  @ColumnInfo(name = "scheduled_at")
  val scheduledAt: String,
)

internal fun DoseRef.toColumns(): DoseRefColumns =
  DoseRefColumns(scheduleId = scheduleId, scheduledAt = scheduledAt.toString())

@Entity(
  tableName = "intakes",
  foreignKeys = [
    ForeignKey(
      entity = MedicationEntity::class,
      parentColumns = ["id"],
      childColumns = ["medication_id"],
      onDelete = ForeignKey.RESTRICT,
    ),
    ForeignKey(
      entity = ScheduleEntity::class,
      parentColumns = ["id"],
      childColumns = ["schedule_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
    ForeignKey(
      entity = StockEntity::class,
      parentColumns = ["id"],
      childColumns = ["stock_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
  ],
  indices = [
    Index(value = ["medication_id"]),
    Index(value = ["schedule_id"]),
    Index(value = ["stock_id"]),
    Index(value = ["scheduled_at"]),
    Index(value = ["schedule_id", "scheduled_at"], unique = true),
  ],
)
data class IntakeEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  @ColumnInfo(name = "medication_id")
  val medicationId: Long,
  @Embedded
  val dose: DoseRefColumns?,
  val kind: IntakeKind,
  @ColumnInfo(name = "recorded_at_epoch_millis")
  val recordedAtEpochMillis: Long,
  @ColumnInfo(name = "logged_at_epoch_millis")
  val loggedAtEpochMillis: Long?,
  val amount: String?,
  @ColumnInfo(name = "stock_id")
  val stockId: Long? = null,
)

internal fun IntakeEntity.toDomain(): Intake {
  val domainDose = dose?.let {
    DoseRef(scheduleId = it.scheduleId, scheduledAt = LocalDateTime.parse(it.scheduledAt))
  }
  return when (kind) {
    IntakeKind.Taken -> {
      val takenAt = Instant.fromEpochMilliseconds(recordedAtEpochMillis)
      Intake.Taken(
        id = id,
        medicationId = medicationId,
        dose = domainDose,
        takenAt = takenAt,
        amount = Amount.parse(requireNotNull(amount) { "Missing amount for Taken intake $id" }),
        recordedAt = loggedAtEpochMillis.toRecordedAtOrPreMigrationFallback(takenAt),
      )
    }
    IntakeKind.Skipped -> {
      require(stockId == null) { "Skipped intake $id counts against Stock" }
      Intake.Skipped(
        id = id,
        medicationId = medicationId,
        dose = domainDose,
        skippedAt = Instant.fromEpochMilliseconds(recordedAtEpochMillis),
      )
    }
  }
}

internal fun Intake.toEntity(): IntakeEntity =
  when (this) {
    is Intake.Taken -> IntakeEntity(
      id = id,
      medicationId = medicationId,
      dose = dose?.toColumns(),
      kind = IntakeKind.Taken,
      recordedAtEpochMillis = takenAt.toEpochMilliseconds(),
      loggedAtEpochMillis = recordedAt.toEpochMilliseconds(),
      amount = amount.toDecimalString(),
    )
    is Intake.Skipped -> IntakeEntity(
      id = id,
      medicationId = medicationId,
      dose = dose?.toColumns(),
      kind = IntakeKind.Skipped,
      recordedAtEpochMillis = skippedAt.toEpochMilliseconds(),
      loggedAtEpochMillis = skippedAt.toEpochMilliseconds(),
      amount = null,
    )
  }

private fun Long?.toRecordedAtOrPreMigrationFallback(takenAt: Instant): Instant =
  this?.let(Instant::fromEpochMilliseconds) ?: takenAt
