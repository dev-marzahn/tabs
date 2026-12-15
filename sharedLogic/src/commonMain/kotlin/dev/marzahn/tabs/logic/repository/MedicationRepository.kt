package dev.marzahn.tabs.logic.repository

import dev.marzahn.tabs.logic.database.MedicationDao
import dev.marzahn.tabs.logic.database.toDomain
import dev.marzahn.tabs.logic.database.toEntity
import dev.marzahn.tabs.logic.model.Medication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MedicationRepository(
  private val medicationDao: MedicationDao,
) {
  suspend fun add(medication: Medication): Medication {
    val id = medicationDao.insert(medication.copy(id = 0).toEntity())
    return medication.copy(id = id)
  }

  suspend fun getById(id: Long): Medication? = medicationDao.getById(id)?.toDomain()

  suspend fun getAll(): List<Medication> = medicationDao.getAll().map { it.toDomain() }

  fun observeAll(): Flow<List<Medication>> =
    medicationDao.observeAll().map { entities -> entities.map { it.toDomain() } }
}
