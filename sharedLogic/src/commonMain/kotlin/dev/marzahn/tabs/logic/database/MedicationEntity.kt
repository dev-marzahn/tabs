package dev.marzahn.tabs.logic.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm

@Entity(tableName = "medications")
data class MedicationEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  val name: String,
  val strength: String?,
  val form: MedicationForm,
  val unit: String,
)

internal fun MedicationEntity.toDomain(): Medication =
  Medication(
    id = id,
    name = name,
    strength = strength,
    form = form,
    unit = unit,
  )

internal fun Medication.toEntity(): MedicationEntity =
  MedicationEntity(
    id = id,
    name = name,
    strength = strength,
    form = form,
    unit = unit,
  )
