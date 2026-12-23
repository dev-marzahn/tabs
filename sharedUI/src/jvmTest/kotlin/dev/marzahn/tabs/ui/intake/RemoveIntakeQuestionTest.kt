package dev.marzahn.tabs.ui.intake

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.marzahn.tabs.logic.model.Amount
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import kotlinx.datetime.LocalTime
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RemoveIntakeQuestionTest {
  private val originalLocale = Locale.getDefault()

  @AfterTest
  fun restoreLocale() = Locale.setDefault(originalLocale)

  @Test
  fun theVerbAndTheUnitFitTheAmount() = assertQuestionsReadRightOnAPhoneSetTo(Locale.UK)

  @Test
  fun aPhoneLanguageWithoutASingularKeepsTheEnglishOne() = assertQuestionsReadRightOnAPhoneSetTo(Locale.JAPAN)

  private fun assertQuestionsReadRightOnAPhoneSetTo(locale: Locale) = runComposeUiTest {
    Locale.setDefault(locale)
    val questions = mapOf(
      intake("0.5", "tablet") to "½ tablet of Samplex at 09:02 comes off your log.",
      intake("1", "tablet") to "1 tablet of Samplex at 09:02 comes off your log.",
      intake("1.5", "tablet") to "1½ tablets of Samplex at 09:02 come off your log.",
      intake("2", "tablet") to "2 tablets of Samplex at 09:02 come off your log.",
      intake("5", "ml") to "5 ml of Samplex at 09:02 comes off your log.",
      intake("1", "scoop") to "1 scoop of Samplex at 09:02 comes off your log.",
      intake("2", "scoop") to "2 scoop of Samplex at 09:02 come off your log.",
      intake("1", "Applications") to "1 application of Samplex at 09:02 comes off your log.",
      intake("2", "application") to "2 applications of Samplex at 09:02 come off your log.",
    )
    val shown = mutableMapOf<SavedIntakeSummary, String>()

    setContent {
      questions.keys.forEach { shown[it] = removeIntakeQuestion(it, is24Hour = true) }
    }
    waitForIdle()

    assertEquals(questions.values.toList(), shown.values.toList())
  }

  private fun intake(amount: String, unit: String) = SavedIntakeSummary(
    medication = Medication(name = "Samplex", form = MedicationForm.Other, unit = unit),
    amount = Amount.parse(amount),
    takenAt = LocalTime(9, 2),
  )
}
