package dev.marzahn.tabs.ui.intake

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.marzahn.tabs.ui.common.FieldFocus
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val LARGEST_FONT_SCALE = 2f
private const val PHONE_DENSITY = 2.625f
private val CardOnANarrowPhone = 288.dp
private val TallerThanTheFieldLeavesRoomFor = TextStyle(fontSize = 16.sp)

@OptIn(ExperimentalTestApi::class)
class TakenAtSectionTest {
  private var timesOpened = 0

  @Test
  fun aScreenReaderFindsTheErrorWhenTheLabelStandsOutAboveTheField() = runComposeUiTest {
    showTakenAt(isNow = false, isLaterThanNow = true, labelStyle = TallerThanTheFieldLeavesRoomFor)

    val error = onNode(hasText("This can't be later than now."), useUnmergedTree = true).fetchSemanticsNode()

    assertFalse(error.boundsInRoot.isEmpty, "${error.boundsInRoot} can't be seen")
  }

  @Test
  fun theLongestTimeIsWholeOnANarrowPhoneAtTheLargestFont() = runComposeUiTest {
    showTakenAt(isNow = true, isLaterThanNow = false)

    val time = onNode(hasText("(now)", substring = true))
    val layouts = mutableListOf<TextLayoutResult>()
    time.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read -> assertTrue(read(layouts)) }
    val layout = layouts.single()
    val widestLine = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
    val field = time.fetchSemanticsNode().size

    assertTrue(widestLine <= field.width, "a line of $widestLine px in a field of ${field.width} px")
    assertTrue(layout.size.height <= field.height, "a text of ${layout.size.height} px in ${field.height} px")
  }

  @Test
  fun aTapEnterAndTheSpaceBarEachOpenThePickerOnce() = runComposeUiTest {
    showTakenAt(isNow = true, isLaterThanNow = false)
    val field = onNodeWithText("Time")

    field.performClick()
    assertEquals(1, timesOpened)

    field.requestFocus().performKeyInput { pressKey(Key.Enter) }
    assertEquals(2, timesOpened)

    field.performKeyInput { pressKey(Key.Spacebar) }
    assertEquals(3, timesOpened)
  }

  private fun ComposeUiTest.showTakenAt(
    isNow: Boolean,
    isLaterThanNow: Boolean,
    labelStyle: TextStyle? = null,
  ) = setContent {
    CompositionLocalProvider(LocalDensity provides Density(PHONE_DENSITY, LARGEST_FONT_SCALE)) {
      TabsTheme {
        val typography = MaterialTheme.typography
        MaterialTheme(typography = typography.copy(bodySmall = labelStyle ?: typography.bodySmall)) {
          Box(Modifier.requiredWidth(CardOnANarrowPhone)) {
            TakenAtSection(
              time = IntakeTimeField(LocalTime(22, 48), isNow, isLaterThanNow, isSkipped = false),
              focus = remember { FieldFocus() },
              is24Hour = false,
              onClick = { timesOpened++ },
            )
          }
        }
      }
    }
  }
}
