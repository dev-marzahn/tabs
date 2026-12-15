package dev.marzahn.tabs.ui.home

import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.displayLabel
import dev.marzahn.tabs.ui.common.formatClockTime
import dev.marzahn.tabs.ui.common.formatFullDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeFormattingTest {

  @Test
  fun medicationDisplayLabelIncludesStrengthOnlyWhenPresent() {
    val withStrength = Medication(
      id = 1,
      name = "Examplin",
      strength = "10 mg",
      form = MedicationForm.Tablet,
      unit = "tablet",
    )
    val withoutStrength = withStrength.copy(strength = null)
    val blankStrength = withStrength.copy(strength = "   ")

    assertEquals("Examplin 10 mg", withStrength.displayLabel())
    assertEquals("Examplin", withoutStrength.displayLabel())
    assertEquals("Examplin", blankStrength.displayLabel())
  }

  @Test
  fun formatsAmountPartsWithFractionsKnownUnitsAndNonPluralUnits() {
    val halfTablet = formatAmountParts(Amount.parse("0.5"), "tablet")
    assertEquals("½", halfTablet.quantityText)
    assertEquals(KnownPluralUnit.Tablet, halfTablet.knownUnit)
    assertFalse(halfTablet.isPlural)

    val oneTablet = formatAmountParts(Amount.parse("1"), "tablet")
    assertEquals("1", oneTablet.quantityText)
    assertEquals(KnownPluralUnit.Tablet, oneTablet.knownUnit)
    assertFalse(oneTablet.isPlural)

    val twoTablets = formatAmountParts(Amount.parse("2"), "tablet")
    assertEquals("2", twoTablets.quantityText)
    assertEquals(KnownPluralUnit.Tablet, twoTablets.knownUnit)
    assertTrue(twoTablets.isPlural)

    val oneAndHalfPatches = formatAmountParts(Amount.parse("1.5"), "patch")
    assertEquals("1½", oneAndHalfPatches.quantityText)
    assertEquals(KnownPluralUnit.Patch, oneAndHalfPatches.knownUnit)
    assertTrue(oneAndHalfPatches.isPlural)

    val liquid = formatAmountParts(Amount.parse("2.5"), "ml")
    assertEquals("2.5", liquid.quantityText)
    assertEquals("ml", liquid.unitText)
    assertNull(liquid.knownUnit)
    assertFalse(liquid.isPlural)
  }

  @Test
  fun formatsClockTimesIn24And12HourModes() {
    assertEquals("00:00", formatClockTime(LocalTime(0, 0), is24Hour = true))
    assertEquals("00:15", formatClockTime(LocalTime(0, 15), is24Hour = true))
    assertEquals("08:00", formatClockTime(LocalTime(8, 0), is24Hour = true))
    assertEquals("18:30", formatClockTime(LocalTime(18, 30), is24Hour = true))
    assertEquals("23:59", formatClockTime(LocalTime(23, 59), is24Hour = true))

    assertEquals("12:00\u00A0am", formatClockTime(LocalTime(0, 0), is24Hour = false))
    assertEquals("12:15\u00A0am", formatClockTime(LocalTime(0, 15), is24Hour = false))
    assertEquals("8:00\u00A0am", formatClockTime(LocalTime(8, 0), is24Hour = false))
    assertEquals("12:00\u00A0pm", formatClockTime(LocalTime(12, 0), is24Hour = false))
    assertEquals("6:30\u00A0pm", formatClockTime(LocalTime(18, 30), is24Hour = false))
    assertEquals("11:59\u00A0pm", formatClockTime(LocalTime(23, 59), is24Hour = false))
  }

  @Test
  fun formatsTodayHeaderDateInUkStyle() {
    assertEquals("Tuesday 15 December", formatFullDate(LocalDate(2026, 12, 15)))
    assertEquals("Monday 4 January", formatFullDate(LocalDate(2027, 1, 4)))
  }

  @Test
  fun classifiesNextDoseWhenAcrossTomorrowWeekdayAndFurtherDates() {
    val today = LocalDate(2026, 12, 15)

    assertEquals(
      NextDoseWhen.Tomorrow("08:00"),
      classifyNextDoseWhen(LocalDateTime(2026, 12, 16, 8, 0), today, is24Hour = true),
    )
    assertEquals(
      NextDoseWhen.Tomorrow("8:00\u00A0am"),
      classifyNextDoseWhen(LocalDateTime(2026, 12, 16, 8, 0), today, is24Hour = false),
    )
    assertEquals(
      NextDoseWhen.Weekday("Thursday", "08:00"),
      classifyNextDoseWhen(LocalDateTime(2026, 12, 17, 8, 0), today, is24Hour = true),
    )
    assertEquals(
      NextDoseWhen.Date("Mon 4 Jan", "8:00\u00A0pm"),
      classifyNextDoseWhen(LocalDateTime(2027, 1, 4, 20, 0), today, is24Hour = false),
    )
  }
}
