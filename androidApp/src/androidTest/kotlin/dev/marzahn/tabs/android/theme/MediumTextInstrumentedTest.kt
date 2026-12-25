package dev.marzahn.tabs.android.theme

import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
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
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.ui.firstrun.FirstRunStorage
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.home_action_settings
import dev.marzahn.tabs.ui.resources.settings_privacy_section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class MediumTextInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  @Before
  fun setUp() = GlobalContext.get().get<FirstRunStorage>().markCompleted()

  @Test
  @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.O_MR1)
  fun aGroupHeaderShowsInThePhonesMediumFontOnAndroid8() {
    val phonesMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    assertNotEquals("This phone has no Medium font", Typeface.DEFAULT, phonesMedium)

    ActivityScenario.launch(MainActivity::class.java).use {
      compose.click(hasContentDescription(text(Res.string.home_action_settings)))

      val header = compose.awaitNode(hasText(text(Res.string.settings_privacy_section)))

      assertEquals(phonesMedium, header.shownTypeface())
    }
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
