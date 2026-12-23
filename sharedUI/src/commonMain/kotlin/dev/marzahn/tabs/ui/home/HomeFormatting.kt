package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_amount_with_unit
import dev.marzahn.tabs.ui.resources.home_next_day_time
import dev.marzahn.tabs.ui.resources.home_next_tomorrow
import dev.marzahn.tabs.ui.resources.home_unit_application_more
import dev.marzahn.tabs.ui.resources.home_unit_application_one
import dev.marzahn.tabs.ui.resources.home_unit_capsule_more
import dev.marzahn.tabs.ui.resources.home_unit_capsule_one
import dev.marzahn.tabs.ui.resources.home_unit_dose_more
import dev.marzahn.tabs.ui.resources.home_unit_dose_one
import dev.marzahn.tabs.ui.resources.home_unit_drop_more
import dev.marzahn.tabs.ui.resources.home_unit_drop_one
import dev.marzahn.tabs.ui.resources.home_unit_injection_more
import dev.marzahn.tabs.ui.resources.home_unit_injection_one
import dev.marzahn.tabs.ui.resources.home_unit_lozenge_more
import dev.marzahn.tabs.ui.resources.home_unit_lozenge_one
import dev.marzahn.tabs.ui.resources.home_unit_patch_more
import dev.marzahn.tabs.ui.resources.home_unit_patch_one
import dev.marzahn.tabs.ui.resources.home_unit_puff_more
import dev.marzahn.tabs.ui.resources.home_unit_puff_one
import dev.marzahn.tabs.ui.resources.home_unit_sachet_more
import dev.marzahn.tabs.ui.resources.home_unit_sachet_one
import dev.marzahn.tabs.ui.resources.home_unit_spray_more
import dev.marzahn.tabs.ui.resources.home_unit_spray_one
import dev.marzahn.tabs.ui.resources.home_unit_suppository_more
import dev.marzahn.tabs.ui.resources.home_unit_suppository_one
import dev.marzahn.tabs.ui.resources.home_unit_tablet_more
import dev.marzahn.tabs.ui.resources.home_unit_tablet_one
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.format
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val TOMORROW_OFFSET_DAYS = 1
private const val WEEK_END_OFFSET_DAYS = 6

private val NonPluralUnits = setOf("ml", "mg", "mcg", "µg", "g", "kg", "l", "%", "iu")
private val OneAmount = Amount.parse("1")
private val VulgarFractions = mapOf(
  Amount.parse("0.25") to "¼",
  Amount.parse("0.5") to "½",
  Amount.parse("0.75") to "¾",
  Amount.parse("1.25") to "1¼",
  Amount.parse("1.5") to "1½",
  Amount.parse("1.75") to "1¾",
)

private val WeekdayFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
}

private val ShortDateFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED)
  char(' ')
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_ABBREVIATED)
}

internal enum class KnownPluralUnit(val one: StringResource, val more: StringResource) {
  Tablet(Res.string.home_unit_tablet_one, Res.string.home_unit_tablet_more),
  Capsule(Res.string.home_unit_capsule_one, Res.string.home_unit_capsule_more),
  Patch(Res.string.home_unit_patch_one, Res.string.home_unit_patch_more),
  Drop(Res.string.home_unit_drop_one, Res.string.home_unit_drop_more),
  Puff(Res.string.home_unit_puff_one, Res.string.home_unit_puff_more),
  Spray(Res.string.home_unit_spray_one, Res.string.home_unit_spray_more),
  Injection(Res.string.home_unit_injection_one, Res.string.home_unit_injection_more),
  Sachet(Res.string.home_unit_sachet_one, Res.string.home_unit_sachet_more),
  Application(Res.string.home_unit_application_one, Res.string.home_unit_application_more),
  Suppository(Res.string.home_unit_suppository_one, Res.string.home_unit_suppository_more),
  Lozenge(Res.string.home_unit_lozenge_one, Res.string.home_unit_lozenge_more),
  Dose(Res.string.home_unit_dose_one, Res.string.home_unit_dose_more),
}

private val KnownUnitsByKey = mapOf(
  "tablet" to KnownPluralUnit.Tablet,
  "tablets" to KnownPluralUnit.Tablet,
  "capsule" to KnownPluralUnit.Capsule,
  "capsules" to KnownPluralUnit.Capsule,
  "patch" to KnownPluralUnit.Patch,
  "patches" to KnownPluralUnit.Patch,
  "drop" to KnownPluralUnit.Drop,
  "drops" to KnownPluralUnit.Drop,
  "puff" to KnownPluralUnit.Puff,
  "puffs" to KnownPluralUnit.Puff,
  "spray" to KnownPluralUnit.Spray,
  "sprays" to KnownPluralUnit.Spray,
  "injection" to KnownPluralUnit.Injection,
  "injections" to KnownPluralUnit.Injection,
  "sachet" to KnownPluralUnit.Sachet,
  "sachets" to KnownPluralUnit.Sachet,
  "application" to KnownPluralUnit.Application,
  "applications" to KnownPluralUnit.Application,
  "suppository" to KnownPluralUnit.Suppository,
  "suppositories" to KnownPluralUnit.Suppository,
  "lozenge" to KnownPluralUnit.Lozenge,
  "lozenges" to KnownPluralUnit.Lozenge,
  "dose" to KnownPluralUnit.Dose,
  "doses" to KnownPluralUnit.Dose,
)

internal data class FormattedAmountParts(
  val quantityText: String,
  val unitText: String,
  val knownUnit: KnownPluralUnit?,
  val isPlural: Boolean,
)

internal sealed interface NextDoseWhen {
  data class Tomorrow(val timeText: String) : NextDoseWhen
  data class Weekday(val dayName: String, val timeText: String) : NextDoseWhen
  data class Date(val dateText: String, val timeText: String) : NextDoseWhen
}

internal fun formatAmountParts(amount: Amount, unit: String): FormattedAmountParts {
  val trimmedUnit = unit.trim()
  val lowerUnit = trimmedUnit.lowercase()
  if (lowerUnit in NonPluralUnits) {
    return FormattedAmountParts(
      quantityText = amount.toDecimalString(),
      unitText = trimmedUnit,
      knownUnit = null,
      isPlural = false,
    )
  }
  val quantityText = VulgarFractions[amount] ?: amount.toDecimalString()
  return FormattedAmountParts(
    quantityText = quantityText,
    unitText = trimmedUnit,
    knownUnit = KnownUnitsByKey[lowerUnit],
    isPlural = amount > OneAmount,
  )
}

@Composable
internal fun formatAmountWithUnit(amount: Amount, unit: String): String =
  formatAmountWithUnit(formatAmountParts(amount, unit))

@Composable
internal fun formatAmountWithUnit(parts: FormattedAmountParts): String =
  if (parts.knownUnit != null) {
    stringResource(if (parts.isPlural) parts.knownUnit.more else parts.knownUnit.one, parts.quantityText)
  } else {
    stringResource(Res.string.home_amount_with_unit, parts.quantityText, parts.unitText)
  }

internal fun classifyNextDoseWhen(
  dueAt: LocalDateTime,
  today: LocalDate,
  is24Hour: Boolean,
): NextDoseWhen {
  val timeText = formatClockTime(dueAt.time, is24Hour)
  val daysAhead = today.daysUntil(dueAt.date)
  return when {
    daysAhead == TOMORROW_OFFSET_DAYS -> NextDoseWhen.Tomorrow(timeText)
    daysAhead in (TOMORROW_OFFSET_DAYS + 1)..WEEK_END_OFFSET_DAYS ->
      NextDoseWhen.Weekday(dueAt.date.format(WeekdayFormat), timeText)
    else -> NextDoseWhen.Date(dueAt.date.format(ShortDateFormat), timeText)
  }
}

@Composable
internal fun formatNextDoseWhen(
  dueAt: LocalDateTime,
  today: LocalDate,
  is24Hour: Boolean,
): String =
  when (val nextWhen = classifyNextDoseWhen(dueAt, today, is24Hour)) {
    is NextDoseWhen.Tomorrow -> stringResource(Res.string.home_next_tomorrow, nextWhen.timeText)
    is NextDoseWhen.Weekday -> stringResource(Res.string.home_next_day_time, nextWhen.dayName, nextWhen.timeText)
    is NextDoseWhen.Date -> stringResource(Res.string.home_next_day_time, nextWhen.dateText, nextWhen.timeText)
  }
