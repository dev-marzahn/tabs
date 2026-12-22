package dev.marzahn.tabs.logic.catalogue

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm

private const val PUFF = "puff"
private val unitsOfOnePuff = listOf(PUFF, "dose", "actuation")
private val whitespace = Regex("\\s+")
private val endingInConsonantAndY = Regex("[^aeiou]y$")
private val endingInSibilant = Regex("(s|x|z|ch|sh)$")

fun Catalogue.packSizesFor(medication: Medication): List<Amount> {
  val name = medication.name.normalized()
  val strength = medication.strength.orEmpty().normalized()
  val units = medication.packUnits()
  return entries
    .filter { it.form == medication.form }
    .filter { it.name.normalized() == name && it.strength.orEmpty().normalized() == strength }
    .flatMap { it.packSizes }
    .mapNotNull { packSize -> quantityOrNull(packSize, units) }
    .distinct()
    .sorted()
}

private fun Medication.packUnits(): List<String> {
  val ownUnit = unit.normalized()
  val countsPuffs = form == MedicationForm.Inhaler && isSameUnit(ownUnit, PUFF)
  return if (countsPuffs) unitsOfOnePuff else listOf(ownUnit)
}

private fun quantityOrNull(packSize: String, units: List<String>): Amount? {
  val text = packSize.normalized()
  val packUnit = text.substringAfter(' ', missingDelimiterValue = "")
  return if (units.any { isSameUnit(it, packUnit) }) Amount.parseOrNull(text.substringBefore(' ')) else null
}

private fun isSameUnit(one: String, other: String): Boolean =
  one == other || one.plural() == other || one == other.plural()

private fun String.plural(): String = when {
  endingInConsonantAndY.containsMatchIn(this) -> dropLast(1) + "ies"
  endingInSibilant.containsMatchIn(this) -> this + "es"
  else -> this + "s"
}

private fun String.normalized(): String = trim().replace(whitespace, " ").lowercase()
