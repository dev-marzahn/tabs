package dev.marzahn.tabs.android.theme

import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.resolveAsTypeface
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import dev.marzahn.tabs.android.MainActivity
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.logic.repository.MedicationRepository
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeEntry
import dev.marzahn.tabs.logic.repository.UnscheduledIntakeRepository
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import kotlin.time.Clock

@RunWith(AndroidJUnit4::class)
class MediumTextInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val koin = GlobalContext.get()

  @Before
  fun setUp() = koin.get<FirstRunStorage>().markCompleted()

  @Test
  @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.O_MR1)
  fun aStateLabelShowsInThePhonesMediumFontOnAndroid8() {
    val phonesMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    assertNotEquals("This phone has no Medium font", Typeface.DEFAULT, phonesMedium)
    recordIntakeNow()
    val stateLabel = hasText("Taken", substring = true)

    ActivityScenario.launch(MainActivity::class.java).use {
      compose.awaitNode(stateLabel)

      assertEquals(phonesMedium, compose.onNode(stateLabel, useUnmergedTree = true).shownTypeface())
    }
  }

  private fun recordIntakeNow() = runBlocking {
    val samplex = koin.get<MedicationRepository>()
      .add(Medication(name = "Samplex", form = MedicationForm.Tablet, unit = "tablet", isAsNeeded = true))
    val now = koin.get<Clock>().now()
    val timeZone = koin.get<TimeZoneProvider>().current()
    koin.get<UnscheduledIntakeRepository>()
      .record(samplex.id, UnscheduledIntakeEntry(Amount.parse("1"), takenAt = now, recordedAt = now, timeZone))
  }

  private fun SemanticsNodeInteraction.shownTypeface(): Typeface {
    val layouts = mutableListOf<TextLayoutResult>()
    performSemanticsAction(SemanticsActions.GetTextLayoutResult) { readInto -> val _ = readInto(layouts) }
    val shown = layouts.single().layoutInput
    return shown.fontFamilyResolver.resolveAsTypeface(
      fontFamily = shown.style.fontFamily,
      fontWeight = shown.style.fontWeight ?: FontWeight.Normal,
    ).value
  }
}
