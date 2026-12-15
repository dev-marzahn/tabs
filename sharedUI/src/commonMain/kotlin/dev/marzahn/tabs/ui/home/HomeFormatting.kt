package dev.marzahn.tabs.ui.home

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_amount_with_unit
import dev.marzahn.tabs.ui.resources.home_next_day_time
import dev.marzahn.tabs.ui.resources.home_next_tomorrow
import dev.marzahn.tabs.ui.resources.home_unit_capsule
import dev.marzahn.tabs.ui.resources.home_unit_dose
import dev.marzahn.tabs.ui.resources.home_unit_drop
import dev.marzahn.tabs.ui.resources.home_unit_injection
import dev.marzahn.tabs.ui.resources.home_unit_lozenge
import dev.marzahn.tabs.ui.resources.home_unit_patch
import dev.marzahn.tabs.ui.resources.home_unit_puff
import dev.marzahn.tabs.ui.resources.home_unit_sachet
import dev.marzahn.tabs.ui.resources.home_unit_spray
import dev.marzahn.tabs.ui.resources.home_unit_suppository
import dev.marzahn.tabs.ui.resources.home_unit_tablet
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.format
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val TOMORROW_OFFSET_DAYS = 1
private const val WEEK_END_OFFSET_DAYS = 6
private const val SINGULAR_QUANTITY = 1
private const val PLURAL_QUANTITY = 2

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

private val Clock24Format = LocalTime.Format {
  hour()
  char(':')
  minute()
}

private val Clock12Format = LocalTime.Format {
  amPmHour(Padding.NONE)
  char(':')
  minute()
  char(' ')
  amPmMarker("am", "pm")
}

private val TodayDateFormat = LocalDate.Format {
  dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
  char(' ')
  day(Padding.NONE)
  char(' ')
  monthName(MonthNames.ENGLISH_FULL)
}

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

internal enum class KnownPluralUnit(val resource: PluralStringResource) {
  Tablet(Res.plurals.home_unit_tablet),
  Capsule(Res.plurals.home_unit_capsule),
  Patch(Res.plurals.home_unit_patch),
  Drop(Res.plurals.home_unit_drop),
  Puff(Res.plurals.home_unit_puff),
  Spray(Res.plurals.home_unit_spray),
  Injection(Res.plurals.home_unit_injection),
  Sachet(Res.plurals.home_unit_sachet),
  Suppository(Res.plurals.home_unit_suppository),
  Lozenge(Res.plurals.home_unit_lozenge),
  Dose(Res.plurals.home_unit_dose),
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

fun Medication.displayLabel(): String =
  if (strength.isNullOrBlank()) name else "$name $strength"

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
internal fun formatAmountWithUnit(amount: Amount, unit: String): String {
  val parts = formatAmountParts(amount, unit)
  val known = parts.knownUnit
  return if (known != null) {
    val pluralQuantity = if (parts.isPlural) PLURAL_QUANTITY else SINGULAR_QUANTITY
    pluralStringResource(known.resource, pluralQuantity, parts.quantityText)
  } else {
    stringResource(Res.string.home_amount_with_unit, parts.quantityText, parts.unitText)
  }
}

fun formatClockTime(time: LocalTime, is24Hour: Boolean): String =
  if (is24Hour) time.format(Clock24Format) else time.format(Clock12Format)

fun formatTodayDate(date: LocalDate): String = date.format(TodayDateFormat)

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
