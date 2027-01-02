package dev.marzahn.tabs.android.reminders

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class AndroidReminderStringsInstrumentedTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Test
  fun aPhoneLanguageWithoutASingularKeepsTheEnglishOne() {
    assertCountsReadAsInEnglish(phoneLanguage = "ja")
  }

  @Test
  fun aPhoneLanguageWithItsOwnDigitsKeepsTheEnglishOnes() {
    assertCountsReadAsInEnglish(phoneLanguage = "ar-EG")
  }

  private fun assertCountsReadAsInEnglish(phoneLanguage: String) {
    val phone = context.createConfigurationContext(
      Configuration().apply { setLocale(Locale.forLanguageTag(phoneLanguage)) },
    )
    val strings = AndroidReminderStrings(phone)

    assertEquals("1 medication due", strings.medicationsDue(1))
    assertEquals("2 medications due", strings.medicationsDue(2))
    assertEquals("and 1 more", strings.moreDoses(1))
  }
}
