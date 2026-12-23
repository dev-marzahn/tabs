package dev.marzahn.tabs.logic.model

import kotlin.time.Instant

enum class MedicationForm(
  val defaultUnit: String?,
  val usesVulgarFractions: Boolean = false,
) {
  Tablet("tablet", usesVulgarFractions = true),
  Capsule("capsule", usesVulgarFractions = true),
  Liquid("ml"),
  Inhaler("puff"),
  Patch("patch"),
  Injection("injection"),
  Drops("drop"),
  Sachet("sachet"),
  Cream("application"),
  Other(null),
}

data class Medication(
  val id: Long = 0,
  val name: String,
  val strength: String? = null,
  val form: MedicationForm,
  val unit: String,
  val isAsNeeded: Boolean = false,
  val archivedAt: Instant? = null,
) {
  val isArchived: Boolean
    get() = archivedAt != null

  init {
    require(name.isNotBlank()) { "Medication name must not be blank" }
    require(unit.isNotBlank()) { "Medication unit must not be blank" }
  }
}
