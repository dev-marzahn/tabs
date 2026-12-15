package dev.marzahn.tabs.logic.model

enum class MedicationForm(val defaultUnit: String?) {
  Tablet("tablet"),
  Capsule("capsule"),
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
) {
  init {
    require(name.isNotBlank()) { "Medication name must not be blank" }
    require(unit.isNotBlank()) { "Medication unit must not be blank" }
  }
}
