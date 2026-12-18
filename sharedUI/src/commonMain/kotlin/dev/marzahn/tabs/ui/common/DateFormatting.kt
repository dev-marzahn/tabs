package dev.marzahn.tabs.ui.common

import androidx.compose.runtime.Composable
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.add_medication_date_field_format
import dev.marzahn.tabs.ui.resources.add_medication_month_short_apr
import dev.marzahn.tabs.ui.resources.add_medication_month_short_aug
import dev.marzahn.tabs.ui.resources.add_medication_month_short_dec
import dev.marzahn.tabs.ui.resources.add_medication_month_short_feb
import dev.marzahn.tabs.ui.resources.add_medication_month_short_jan
import dev.marzahn.tabs.ui.resources.add_medication_month_short_jul
import dev.marzahn.tabs.ui.resources.add_medication_month_short_jun
import dev.marzahn.tabs.ui.resources.add_medication_month_short_mar
import dev.marzahn.tabs.ui.resources.add_medication_month_short_may
import dev.marzahn.tabs.ui.resources.add_medication_month_short_nov
import dev.marzahn.tabs.ui.resources.add_medication_month_short_oct
import dev.marzahn.tabs.ui.resources.add_medication_month_short_sep
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun formatFieldDate(date: LocalDate): String = stringResource(
  Res.string.add_medication_date_field_format,
  date.day,
  stringResource(shortMonthRes(date.month)),
  date.year,
)

private fun shortMonthRes(month: Month): StringResource = when (month) {
  Month.JANUARY -> Res.string.add_medication_month_short_jan
  Month.FEBRUARY -> Res.string.add_medication_month_short_feb
  Month.MARCH -> Res.string.add_medication_month_short_mar
  Month.APRIL -> Res.string.add_medication_month_short_apr
  Month.MAY -> Res.string.add_medication_month_short_may
  Month.JUNE -> Res.string.add_medication_month_short_jun
  Month.JULY -> Res.string.add_medication_month_short_jul
  Month.AUGUST -> Res.string.add_medication_month_short_aug
  Month.SEPTEMBER -> Res.string.add_medication_month_short_sep
  Month.OCTOBER -> Res.string.add_medication_month_short_oct
  Month.NOVEMBER -> Res.string.add_medication_month_short_nov
  Month.DECEMBER -> Res.string.add_medication_month_short_dec
}
