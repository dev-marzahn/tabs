package dev.marzahn.tabs.android.history

import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.logic.database.RoomTransactionRunner
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.doses.Doses
import dev.marzahn.tabs.logic.doses.History
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.DayPattern
import dev.marzahn.tabs.logic.model.Intake
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.model.ScheduleTime
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import dev.marzahn.tabs.logic.repository.IntakeRepository
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.ScheduleRepository
import dev.marzahn.tabs.logic.repository.ScheduleVersioning
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.history.HistoryScreen
import dev.marzahn.tabs.ui.history.HistoryTab
import dev.marzahn.tabs.ui.history.HistoryViewModel
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeoutException
import kotlin.time.Clock
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class HistoryScreenInstrumentedTest {

  private val utc = TimeZone.UTC

  @Test
  fun rendersDayHistoryWithArchivedRowInLightDarkAndLargeFontScale() {
    val fixture = createPopulatedFixture()
    try {
      val viewModel = fixture.createViewModel()
      viewModel.selectDate(LocalDate(2026, 12, 8))

      var darkTheme by mutableStateOf(false)
      var fontScale by mutableFloatStateOf(1f)

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { darkTheme }, { fontScale })
        assertTrue(awaitVisibleText("Tuesday 8 December"))
        assertTrue(awaitVisibleText("Examplin 10 mg"))
        assertTrue(awaitVisibleText("Samplex 200 mg"))
        assertTrue(awaitVisibleText("Placebrin 1 mg"))
        assertTrue(awaitVisibleText("½ tablet · archived"))
        assertTrue(awaitVisibleText("Testorin 20 mg"))

        val lightLuminance = averageBodyLuminance()
        assertTrue(
          "Expected light luminance > $LIGHT_LUMINANCE_MIN, was $lightLuminance",
          lightLuminance > LIGHT_LUMINANCE_MIN,
        )
        val normalRowBounds = assertNotNullAndReturn(nodeBoundsForText("Examplin 10 mg"))

        scenario.onActivity { darkTheme = true }
        assertTrue(awaitCondition { averageBodyLuminance() < DARK_LUMINANCE_MAX })
        val darkLuminance = averageBodyLuminance()
        assertTrue(
          "Expected luminance drop > $MIN_THEME_LUMINANCE_DELTA ($lightLuminance -> $darkLuminance)",
          lightLuminance - darkLuminance > MIN_THEME_LUMINANCE_DELTA,
        )
        assertTrue(awaitVisibleText("Tuesday 8 December"))

        scenario.onActivity {
          darkTheme = false
          fontScale = 2f
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val scaledGrew = awaitCondition {
          val scaledBounds = nodeBoundsForText("Examplin 10 mg")
          scaledBounds != null && scaledBounds.height() > normalRowBounds.height()
        }
        val finalRowHeight = nodeBoundsForText("Examplin 10 mg")?.height()
        assertTrue(
          "Expected Examplin row height > ${normalRowBounds.height()} at 200% font scale, was $finalRowHeight",
          scaledGrew,
        )
        assertTrue(awaitVisibleText("Tuesday 8 December"))
      }
    } finally {
      fixture.close()
    }
  }

  @Test
  fun rendersAdherenceInLightDarkAndLargeFontScale() {
    val fixture = createPopulatedFixture()
    try {
      val viewModel = fixture.createViewModel()
      viewModel.selectTab(HistoryTab.Adherence)

      var darkTheme by mutableStateOf(false)
      var fontScale by mutableFloatStateOf(1f)

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { darkTheme }, { fontScale })
        assertTrue(awaitVisibleText("Last 7 days"))
        assertTrue(awaitVisibleText("Last 30 days"))
        assertTrue(awaitVisibleText("Nothing to count yet. A dose counts once it's taken, skipped or missed."))

        val lightLuminance = averageBodyLuminance()
        assertTrue(lightLuminance > LIGHT_LUMINANCE_MIN)
        val normalCardBounds = assertNotNullAndReturn(nodeBoundsForText("Demoxil 250 mg"))

        scenario.onActivity { darkTheme = true }
        assertTrue(awaitCondition { averageBodyLuminance() < DARK_LUMINANCE_MAX })
        assertTrue(lightLuminance - averageBodyLuminance() > MIN_THEME_LUMINANCE_DELTA)
        assertTrue(awaitVisibleText("Last 7 days"))

        scenario.onActivity {
          darkTheme = false
          fontScale = 2f
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val cardGrew = awaitCondition {
          val scaledCardBounds = nodeBoundsForText("Demoxil 250 mg")
          scaledCardBounds != null && scaledCardBounds.height() > normalCardBounds.height()
        }
        val finalCardHeight = nodeBoundsForText("Demoxil 250 mg")?.height()
        assertTrue(
          "Expected Demoxil card height > ${normalCardBounds.height()} at 200% font scale, was $finalCardHeight",
          cardGrew,
        )
        assertTrue(awaitVisibleText("Demoxil 250 mg"))
      }
    } finally {
      fixture.close()
    }
  }

  @Test
  fun rendersEmptyDayBetweenRecordedDaysAndEmptyAdherencePeriodAndEmptyAdherenceTab() {
    val gapFixture = createEmptyDayAndSinglePeriodFixture()
    try {
      val viewModel = gapFixture.createViewModel()
      viewModel.selectDate(LocalDate(2026, 12, 2))

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { false }, { 1f })
        assertTrue(awaitVisibleText("Nothing recorded"))
        assertTrue(awaitVisibleText("No doses or intakes on this day."))

        scenario.onActivity { viewModel.selectTab(HistoryTab.Adherence) }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertTrue(
          "Expected Examplin 10 mg on Adherence tab; visible=${collectVisibleLabels()}",
          awaitVisibleText("Examplin 10 mg"),
        )
        assertTrue(awaitVisibleText("Nothing to count yet"))
        assertTrue(awaitVisibleText("0 of 2 taken"))
        assertTrue(awaitVisibleText("Veltorin 5 mg"))
        assertTrue(awaitVisibleText("Nothing to count yet. A dose counts once it's taken, skipped or missed."))
      }
    } finally {
      gapFixture.close()
    }

    val asNeededOnlyFixture = createAsNeededOnlyFixture()
    try {
      val viewModel = asNeededOnlyFixture.createViewModel()
      viewModel.selectTab(HistoryTab.Adherence)

      ActivityScenario.launch(MainActivity::class.java).use { scenario ->
        mountHistoryScreen(scenario, viewModel, { false }, { 1f })
        assertTrue(awaitVisibleText("Nothing to count yet"))
        assertTrue(
          awaitVisibleText(
            "Adherence counts the doses of medications with a schedule. Medications taken as needed aren't counted.",
          ),
        )
      }
    } finally {
      asNeededOnlyFixture.close()
    }
  }

  private fun mountHistoryScreen(
    scenario: ActivityScenario<MainActivity>,
    viewModel: HistoryViewModel,
    darkTheme: () -> Boolean,
    fontScale: () -> Float,
  ) {
    scenario.onActivity { activity ->
      activity.setContent {
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = fontScale())) {
          TabsTheme(darkTheme = darkTheme()) {
            HistoryScreen(
              onBack = {},
              viewModel = viewModel,
            )
          }
        }
      }
    }
  }

  private fun createBaseFixture(initialNow: Instant): Fixture {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val db = Room.inMemoryDatabaseBuilder<TabsDatabase>(context)
      .setDriver(BundledSQLiteDriver())
      .build()
    val clock = MutableClock(initialNow)
    val scheduler = object : ReminderScheduler {
      override val exactAlarmsAllowed: Boolean = true
      override suspend fun reschedule() = Unit
    }
    val timeZoneProvider = TimeZoneProvider { utc }
    val tx = RoomTransactionRunner(db)
    val versioning = ScheduleVersioning(db.scheduleDao())
    val schedules = ScheduleRepository(
      db.scheduleDao(),
      versioning,
      db.medicationDao(),
      tx,
      scheduler,
      clock,
      timeZoneProvider,
    )
    val medications = MedicationRepository(db.medicationDao(), versioning, db.intakeDao(), tx, scheduler, clock)
    val intakes = IntakeRepository(db.intakeDao(), db.scheduleDao(), scheduler, clock, timeZoneProvider)
    val unscheduled = UnscheduledIntakeRepository(db.intakeDao(), db.medicationDao(), tx, clock, timeZoneProvider)
    val doses = Doses(medications, schedules, intakes, clock, timeZoneProvider)
    val history = History(doses, medications, schedules, intakes, unscheduled, clock, timeZoneProvider)
    return Fixture(db, history, medications, schedules, intakes, unscheduled, doses, clock, timeZoneProvider)
  }

  private fun createPopulatedFixture(): Fixture {
    val fixture = createBaseFixture(Instant.parse("2026-12-01T06:00:00Z"))
    runBlocking {
      val seeded = seedMedications(fixture.medications, fixture.schedules)
      seedIntakes(
        seeded,
        fixture.doses,
        fixture.medications,
        fixture.schedules,
        fixture.intakes,
        fixture.unscheduled,
        fixture.clock,
      )
    }
    return fixture
  }

  private fun createEmptyDayAndSinglePeriodFixture(): Fixture {
    val fixture = createBaseFixture(Instant.parse("2026-12-01T06:00:00Z"))
    runBlocking {
      val examplin = fixture.medications.add(
        Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
      )
      fixture.schedules.add(
        medicationId = examplin.id,
        times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
        dayPattern = DayPattern.EveryNDays(2),
        startDate = LocalDate(2026, 12, 1),
        endDate = LocalDate(2026, 12, 3),
      )
      val veltorin = fixture.medications.add(
        Medication(name = "Veltorin", strength = "5 mg", form = MedicationForm.Tablet, unit = "tablet"),
      )
      fixture.clock.current = Instant.parse("2026-12-15T13:05:00Z")
      fixture.schedules.add(
        medicationId = veltorin.id,
        times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
        dayPattern = DayPattern.Daily,
        startDate = LocalDate(2026, 12, 15),
      )
    }
    return fixture
  }

  private fun createAsNeededOnlyFixture(): Fixture {
    val fixture = createBaseFixture(Instant.parse("2026-12-15T13:05:00Z"))
    runBlocking {
      fixture.medications.add(
        Medication(
          name = "Samplex",
          strength = "200 mg",
          form = MedicationForm.Tablet,
          unit = "tablet",
          isAsNeeded = true,
        ),
      )
    }
    return fixture
  }

  private suspend fun seedMedications(
    medications: MedicationRepository,
    schedules: ScheduleRepository,
  ): SeededMedications {
    val demoxil = medications.add(
      Medication(name = "Demoxil", strength = "250 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    schedules.add(
      medicationId = demoxil.id,
      times = listOf(ScheduleTime(LocalTime(13, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 1),
    )
    val examplin = medications.add(
      Medication(name = "Examplin", strength = "10 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = examplin.id,
      times = listOf(ScheduleTime(LocalTime(8, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 1),
    )
    val placebrin = medications.add(
      Medication(name = "Placebrin", strength = "1 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    schedules.add(
      medicationId = placebrin.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("0.5"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 1),
    )
    val testorin = medications.add(
      Medication(name = "Testorin", strength = "20 mg", form = MedicationForm.Capsule, unit = "capsule"),
    )
    schedules.add(
      medicationId = testorin.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 8),
    )
    val samplex = medications.add(
      Medication(
        name = "Samplex",
        strength = "200 mg",
        form = MedicationForm.Tablet,
        unit = "tablet",
        isAsNeeded = true,
      ),
    )
    return SeededMedications(demoxil.id, examplin.id, placebrin.id, testorin.id, samplex.id)
  }

  @Suppress("LongParameterList")
  private suspend fun seedIntakes(
    seeded: SeededMedications,
    doses: Doses,
    medications: MedicationRepository,
    schedules: ScheduleRepository,
    intakes: IntakeRepository,
    unscheduled: UnscheduledIntakeRepository,
    clock: MutableClock,
  ) {
    val start = LocalDate(2026, 12, 1)
    for (offset in 0..13) {
      val day = start.plus(offset, DateTimeUnit.DAY)
      clock.current = Instant.parse("${day}T13:10:00Z")
      val dayDoses = doses.forDate(day, utc)
      val demoxilDose = dayDoses.first { it.dose.medication.id == seeded.demoxilId }
      if (day == LocalDate(2026, 12, 4)) {
        intakes.record(
          Intake.Skipped(medicationId = seeded.demoxilId, dose = demoxilDose.dose.ref, skippedAt = clock.current),
        )
      } else {
        intakes.recordTakenForDose(demoxilDose.dose.ref, seeded.demoxilId, Amount.parse("1"), clock.current)
      }
      val examplinDose = dayDoses.first { it.dose.medication.id == seeded.examplinId }
      if (day != LocalDate(2026, 12, 8)) {
        clock.current = Instant.parse("${day}T08:03:00Z")
        intakes.recordTakenForDose(examplinDose.dose.ref, seeded.examplinId, Amount.parse("1"), clock.current)
      }
    }

    clock.current = Instant.parse("2026-12-08T11:15:00Z")
    unscheduled.record(seeded.samplexId, Amount.parse("2"), clock.current)

    clock.current = Instant.parse("2026-12-08T21:04:00Z")
    val dec8Doses = doses.forDate(LocalDate(2026, 12, 8), utc)
    val placebrinDec8 = dec8Doses.first { it.dose.medication.id == seeded.placebrinId }
    intakes.recordTakenForDose(placebrinDec8.dose.ref, seeded.placebrinId, Amount.parse("0.5"), clock.current)
    val testorinDec8 = dec8Doses.first { it.dose.medication.id == seeded.testorinId }
    intakes.record(
      Intake.Skipped(medicationId = seeded.testorinId, dose = testorinDec8.dose.ref, skippedAt = clock.current),
    )

    clock.current = Instant.parse("2026-12-09T09:00:00Z")
    medications.archive(seeded.placebrinId)

    val fresh = medications.add(
      Medication(name = "Veltorin", strength = "5 mg", form = MedicationForm.Tablet, unit = "tablet"),
    )
    clock.current = Instant.parse("2026-12-15T13:05:00Z")
    schedules.add(
      medicationId = fresh.id,
      times = listOf(ScheduleTime(LocalTime(21, 0), Amount.parse("1"))),
      dayPattern = DayPattern.Daily,
      startDate = LocalDate(2026, 12, 15),
    )
  }

  private fun averageBodyLuminance(): Double {
    val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
    try {
      val startX = bitmap.width / 10
      val endX = bitmap.width - startX
      val startY = bitmap.height / 4
      val endY = (bitmap.height * 3) / 4
      var sum = 0.0
      var count = 0
      var y = startY
      while (y < endY) {
        var x = startX
        while (x < endX) {
          val pixel = bitmap.getPixel(x, y)
          sum += LUMINANCE_RED * Color.red(pixel) +
            LUMINANCE_GREEN * Color.green(pixel) +
            LUMINANCE_BLUE * Color.blue(pixel)
          count += 1
          x += PIXEL_SAMPLE_STEP
        }
        y += PIXEL_SAMPLE_STEP
      }
      return if (count == 0) 0.0 else sum / count
    } finally {
      bitmap.recycle()
    }
  }

  private fun nodeBoundsForText(text: String): Rect? {
    val node = allWindowRoots().firstNotNullOfOrNull { root ->
      findNode(root) { candidate ->
        candidate.text?.toString()?.contains(text) == true ||
          candidate.contentDescription?.toString()?.contains(text) == true
      }
    } ?: return null
    val rect = Rect()
    node.getBoundsInScreen(rect)
    return rect
  }

  private fun assertNotNullAndReturn(rect: Rect?): Rect {
    assertNotNull(rect)
    return rect!!
  }

  private fun awaitVisibleText(text: String): Boolean =
    awaitCondition { nodeBoundsForText(text) != null }

  private fun findNode(
    node: AccessibilityNodeInfo?,
    predicate: (AccessibilityNodeInfo) -> Boolean,
  ): AccessibilityNodeInfo? = when {
    node == null -> null
    predicate(node) -> node
    else -> (0 until node.childCount).firstNotNullOfOrNull { index ->
      findNode(node.getChild(index), predicate)
    }
  }

  private fun awaitCondition(condition: () -> Boolean): Boolean {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    if (condition()) return true
    return try {
      uiAutomation.executeAndWaitForEvent({}, { condition() }, WINDOW_UPDATE_TIMEOUT_MS)
      true
    } catch (_: TimeoutException) {
      condition()
    }
  }

  private fun allWindowRoots(): List<AccessibilityNodeInfo> {
    val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      uiAutomation.clearCache()
    }
    return uiAutomation.windows.mapNotNull { it.root } + listOfNotNull(uiAutomation.rootInActiveWindow)
  }

  private fun collectVisibleLabels(): List<String> {
    val labels = mutableListOf<String>()
    fun walk(node: AccessibilityNodeInfo?) {
      if (node == null) return
      node.text?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
      node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
      for (i in 0 until node.childCount) {
        walk(node.getChild(i))
      }
    }
    allWindowRoots().forEach(::walk)
    return labels.distinct()
  }

  private data class SeededMedications(
    val demoxilId: Long,
    val examplinId: Long,
    val placebrinId: Long,
    val testorinId: Long,
    val samplexId: Long,
  )

  private class MutableClock(var current: Instant) : Clock {
    override fun now(): Instant = current
  }

  @Suppress("LongParameterList")
  private class Fixture(
    private val db: TabsDatabase,
    val history: History,
    val medications: MedicationRepository,
    val schedules: ScheduleRepository,
    val intakes: IntakeRepository,
    val unscheduled: UnscheduledIntakeRepository,
    val doses: Doses,
    val clock: MutableClock,
    private val timeZoneProvider: TimeZoneProvider,
  ) {
    fun createViewModel(): HistoryViewModel = HistoryViewModel(
      history = history,
      medicationRepository = medications,
      scheduleRepository = schedules,
      intakeRepository = intakes,
      clock = clock,
      timeZoneProvider = timeZoneProvider,
    )

    fun close() {
      db.close()
    }
  }

  private companion object {
    const val WINDOW_UPDATE_TIMEOUT_MS = 5_000L
    const val PIXEL_SAMPLE_STEP = 40
    const val LIGHT_LUMINANCE_MIN = 180.0
    const val DARK_LUMINANCE_MAX = 80.0
    const val MIN_THEME_LUMINANCE_DELTA = 100.0
    const val LUMINANCE_RED = 0.299
    const val LUMINANCE_GREEN = 0.587
    const val LUMINANCE_BLUE = 0.114
  }
}
