package dev.marzahn.tabs.logic.model

import kotlin.time.Instant

enum class MedicationForm(
  val defaultUnit: String?,
  val pluralUnit: String? = defaultUnit,
  val usesVulgarFractions: Boolean = false,
) {
  Tablet("tablet", pluralUnit = "tablets", usesVulgarFractions = true),
  Capsule("capsule", pluralUnit = "capsules", usesVulgarFractions = true),
  Liquid("ml", pluralUnit = "ml"),
  Inhaler("puff", pluralUnit = "puffs"),
  Patch("patch", pluralUnit = "patches"),
  Injection("injection", pluralUnit = "injections"),
  Drops("drop", pluralUnit = "drops"),
  Sachet("sachet", pluralUnit = "sachets"),
  Cream("application", pluralUnit = "applications"),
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
