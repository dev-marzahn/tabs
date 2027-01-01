package dev.marzahn.tabs.android.reminders

import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.formatAmountWithUnit
import dev.marzahn.tabs.ui.common.displayLabel

data class NamedDoses(val collapsed: String, val expanded: String)

internal fun ReminderStrings.nameDoses(dueText: String, doses: List<Dose>, fontScale: Float): NamedDoses {
  val names = doses.map(::nameDose).fittingAt(fontScale)
  val unnamed = doses.size - names.size
  val lines = listOf(dueText) + names + listOfNotNull(unnamed.takeIf { it > 0 }?.let(::moreDoses))
  return NamedDoses(collapsed = lines.joinToString(" \u00b7 "), expanded = lines.joinToString("\n"))
}

private fun ReminderStrings.nameDose(dose: Dose): String {
  val medication = dose.medication
  return namedDose(
    medication = medication.copy(
      name = medication.name.cutTo(MAX_NAME_LENGTH),
      strength = medication.strength?.cutTo(MAX_STRENGTH_LENGTH),
    ).displayLabel(),
    amount = formatAmountWithUnit(dose.amount, medication.unit.cutTo(MAX_UNIT_LENGTH)),
  )
}

private fun List<String>.fittingAt(fontScale: Float): List<String> {
  val maxTotalLength = if (fontScale <= LARGEST_NORMAL_FONT_SCALE) MAX_TOTAL_LENGTH else MAX_TOTAL_LENGTH_AT_LARGE_FONTS
  val totalLengths = runningFold(0) { total, name -> total + name.length }.drop(1)
  val fitting = totalLengths.count { it <= maxTotalLength }.coerceIn(1, MAX_NAMED_DOSES)
  return take(fitting)
}

private fun String.cutTo(maxLength: Int): String =
  if (length <= maxLength) {
    this
  } else {
    take(maxLength - 1).trimEnd { it.isWhitespace() || it.isHighSurrogate() } + "\u2026"
  }

private const val MAX_NAME_LENGTH = 30
private const val MAX_STRENGTH_LENGTH = 20
private const val MAX_UNIT_LENGTH = 20
private const val MAX_NAMED_DOSES = 5
private const val MAX_TOTAL_LENGTH = 100
private const val MAX_TOTAL_LENGTH_AT_LARGE_FONTS = 60
private const val LARGEST_NORMAL_FONT_SCALE = 1.15f
