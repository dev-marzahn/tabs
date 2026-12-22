package dev.marzahn.tabs.android.reminders

import android.app.Notification
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Dose
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ReminderGroup
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class ExpandedReminderFitInstrumentedTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val dueAt = LocalDateTime(2026, 12, 15, 8, 0)
  private val fireAt = Instant.parse("2026-12-15T08:00:00Z")
  private val left = List(3) { dose("Leftoutin", "10 mg", "1", "tablet") }

  @Test
  fun fiveDosesTwoOfThemLongShowTheLastLineAt115Percent() {
    val lines = linesShown(
      fontScale = 1.15f,
      dose("Longnamed examplin", "100 mg", "1", "tablet"),
      dose("Longnamed placebrin", "20 mg", "1", "ml"),
      dose("Iron", strength = null, "1", "ml"),
      dose("Zinc", strength = null, "1", "ml"),
      dose("Oils", strength = null, "2", "ml"),
    )

    assertEquals("Oils, 2 ml", lines[lines.lastIndex - 1])
    assertEquals("and 3 more", lines.last())
  }

  @Test
  fun threeDosesThatEachWrapShowTheLastLineAt115Percent() {
    val names = listOf("Mammomum", "Wammowam", "Mommawum")
    val wrapping = names.map { dose("$it retard", "100 mg", "2", "tablet") }

    val lines = linesShown(fontScale = 1.15f, *wrapping.toTypedArray())

    assertEquals(names, listOf(lines[1], lines[3], lines[5]).map { it.substringBefore(' ') })
    assertEquals(listOf("and 3 more"), lines.drop(7))
  }

  @Test
  fun theLongestDoseShowsTheLastLineAt200Percent() {
    val longest = dose(
      name = "Longnamed examplin hydrochloride",
      strength = "100 micrograms per actuation",
      amount = "12.25",
      unit = "level measuring spoonfuls",
    )

    assertEquals("and 3 more", linesShown(fontScale = 2f, longest).last())
  }

  private fun linesShown(fontScale: Float, vararg named: Dose): List<String> {
    val phone = context.createConfigurationContext(Configuration().apply { this.fontScale = fontScale })
    val shade = TestShade()
    AndroidReminderNotifier(
      phone,
      ReminderTextFormatter(AndroidReminderStrings(phone)),
      restoreId = { 0 },
      areNamesShown = { true },
      is24HourFormat = { true },
      shade = shade,
    ).show(ReminderGroup(dueAt, fireAt, named.toList() + left), snoozed = true, alert = true)
    var lines = emptyList<String>()
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
      lines = expandedIn(phone, shade.showing(dueAt)).findViewById<TextView>(bigTextId).linesInView()
    }
    return lines
  }

  @Suppress("DEPRECATION")
  private fun expandedIn(phone: Context, notification: Notification): View {
    val systemUi = phone.createPackageContext("com.android.systemui", 0).resources
    val sideMargin = when {
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN ->
        systemUi.systemUiDimension("notification_side_paddings_single")
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> systemUi.systemUiDimension("notification_side_paddings")
      else -> 0f
    }
    val maxHeight = systemUi.systemUiDimension("notification_max_height") * max(1f, phone.fontScale)
    val width = NARROW_SCREEN_DP * phone.resources.displayMetrics.density - 2 * sideMargin
    val shade = FrameLayout(phone)
    val expanded = Notification.Builder.recoverBuilder(phone, notification).createBigContentView().apply(phone, shade)
    shade.addView(expanded)
    shade.measure(
      View.MeasureSpec.makeMeasureSpec(width.roundToInt(), View.MeasureSpec.EXACTLY),
      View.MeasureSpec.makeMeasureSpec(maxHeight.roundToInt(), View.MeasureSpec.AT_MOST),
    )
    shade.layout(0, 0, shade.measuredWidth, shade.measuredHeight)
    return shade
  }

  private fun TextView.linesInView(): List<String> {
    val visibleHeight = visibleHeight()
    return (0 until layout.lineCount)
      .filter { line -> totalPaddingTop + layout.getLineBottom(line) <= visibleHeight }
      .map { line -> layout.text.substring(layout.getLineStart(line), layout.getLineEnd(line)).trim() }
  }

  private fun View.visibleHeight(): Int {
    val parent = parent as? ViewGroup ?: return height
    return minOf(height, parent.visibleHeight() - top)
  }

  private fun Resources.systemUiDimension(name: String): Float {
    val id = getIdentifier(name, "dimen", "com.android.systemui")
    check(id != 0) { "SystemUI has no $name" }
    return getDimension(id)
  }

  private val Context.fontScale: Float
    get() = resources.configuration.fontScale

  private val bigTextId: Int
    get() = Resources.getSystem().getIdentifier("big_text", "id", "android")

  private fun dose(name: String, strength: String?, amount: String, unit: String) = Dose(
    medication = Medication(name = name, strength = strength, form = MedicationForm.Other, unit = unit),
    scheduleId = 1,
    scheduledAt = dueAt,
    fireAt = fireAt,
    amount = Amount.parse(amount),
    missedAt = Instant.parse("2026-12-16T00:00:00Z"),
  )

  private companion object {
    const val NARROWEST_PHONE_DP = 360
    const val OLD_SCREEN_WITH_THE_TEXT_WIDTH_OF_A_NEW_PHONE_DP = 284
    val NARROW_SCREEN_DP = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      NARROWEST_PHONE_DP
    } else {
      OLD_SCREEN_WITH_THE_TEXT_WIDTH_OF_A_NEW_PHONE_DP
    }
  }
}
