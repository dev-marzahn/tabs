package dev.marzahn.tabs.ui.common

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.MedicationForm

enum class AmountFraction(
  val scale: Int,
  val wholeMultiplier: Long,
  val fractionUnits: Long,
) {
  Quarter(scale = 2, wholeMultiplier = 100L, fractionUnits = 25L),
  Half(scale = 1, wholeMultiplier = 10L, fractionUnits = 5L),
  ThreeQuarters(scale = 2, wholeMultiplier = 100L, fractionUnits = 75L),
}

enum class AmountInputMode {
  Fractional,
  Decimal,
  Whole,
}

internal fun amountInputModeFor(form: MedicationForm?): AmountInputMode = when {
  form?.usesVulgarFractions == true -> AmountInputMode.Fractional
  form == MedicationForm.Liquid -> AmountInputMode.Decimal
  else -> AmountInputMode.Whole
}

internal fun amountToInputFields(
  amount: Amount,
  mode: AmountInputMode,
): Pair<String, AmountFraction?> = when (mode) {
  AmountInputMode.Fractional -> {
    val parts = splitAmountForEditor(amount, supportsFractions = true)
    parts.wholeText to parts.fraction?.toAmountFraction()
  }
  AmountInputMode.Decimal, AmountInputMode.Whole -> amount.toDecimalString() to null
}

private fun FractionOption.toAmountFraction(): AmountFraction = when (this) {
  FractionOption.Quarter -> AmountFraction.Quarter
  FractionOption.Half -> AmountFraction.Half
  FractionOption.ThreeQuarters -> AmountFraction.ThreeQuarters
}
