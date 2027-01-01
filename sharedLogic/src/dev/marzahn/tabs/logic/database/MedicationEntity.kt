package dev.marzahn.tabs.logic.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlin.time.Instant

@Entity(tableName = "medications")
data class MedicationEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  val name: String,
  val strength: String?,
  val form: MedicationForm,
  val unit: String,
  @ColumnInfo(name = "is_as_needed", defaultValue = "0")
  val isAsNeeded: Boolean = false,
  @ColumnInfo(name = "archived_at_epoch_millis")
  val archivedAtEpochMillis: Long? = null,
)

internal fun MedicationEntity.toDomain(): Medication =
  Medication(
    id = id,
    name = name,
    strength = strength,
    form = form,
    unit = unit,
    isAsNeeded = isAsNeeded,
    archivedAt = archivedAtEpochMillis?.let(Instant::fromEpochMilliseconds),
  )

internal fun Medication.toEntity(): MedicationEntity =
  MedicationEntity(
    id = id,
    name = name,
    strength = strength,
    form = form,
    unit = unit,
    isAsNeeded = isAsNeeded,
    archivedAtEpochMillis = archivedAt?.toEpochMilliseconds(),
  )
