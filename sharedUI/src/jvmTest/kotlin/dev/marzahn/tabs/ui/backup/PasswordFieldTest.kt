package dev.marzahn.tabs.ui.backup

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.ImeAction
import dev.marzahn.tabs.ui.common.FieldSupport
import dev.marzahn.tabs.ui.test.hasError
import dev.marzahn.tabs.ui.theme.TabsTheme
import java.awt.datatransfer.StringSelection
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class PasswordFieldTest {
  private var password by mutableStateOf("")
  private var support by mutableStateOf<FieldSupport?>(null)
  private val reported = mutableListOf<String>()
  private val passwordsAtImeAction = mutableListOf<String>()

  @Test
  fun aTypedPasswordIsHiddenUntilTheUserShowsIt() = runComposeUiTest {
    showField()

    onNode(hasSetTextAction()).performTextInput("samplex12")
    waitForIdle()
    assertEquals("samplex12", password)
    assertEquals("•••••••••", textForScreenReaders())
    onNode(hasSetTextAction()).assert(isMarkedObfuscated(true))

    onNodeWithContentDescription("Show password").performClick()
    assertEquals("samplex12", textForScreenReaders())
    onNode(hasSetTextAction()).assert(isMarkedObfuscated(false))

    onNodeWithContentDescription("Hide password").performClick()
    assertEquals("•••••••••", textForScreenReaders())
    onNode(hasSetTextAction()).assert(isMarkedObfuscated(true))
  }

  @Test
  fun aHiddenPasswordIsReadWithItsHelpAndThenItsError() = runComposeUiTest {
    password = "samplex"
    support = FieldSupport("At least 8 characters.", isError = false)
    showField()
    onNode(hasSetTextAction()).assertTextEquals("Password", "At least 8 characters.", "•••••••")

    support = FieldSupport("Enter at least 8 characters.", isError = true)
    onNode(hasSetTextAction())
      .assertTextEquals("Password", "Enter at least 8 characters.", "•••••••")
      .assert(hasError("Enter at least 8 characters."))
  }

  @Test
  fun theKeyboardActionSeesTheWholePasswordEvenRightAfterTheLastLetter() = runComposeUiTest {
    showField()
    mainClock.autoAdvance = false

    onNode(hasSetTextAction()).performTextInput("samplex12")
    onNode(hasSetTextAction()).performImeAction()

    assertEquals(listOf("samplex12"), passwordsAtImeAction)

    mainClock.autoAdvance = true
    waitForIdle()
    assertEquals(listOf("samplex12"), reported)
  }

  @Test
  fun aFieldThatOpensWithAPasswordReportsNoChange() = runComposeUiTest {
    password = "samplex12"
    showField()

    onNode(hasSetTextAction()).performImeAction()
    waitForIdle()

    assertEquals(emptyList(), reported)
  }

  @Test
  fun aPasswordCanBePastedWithItsSpaces() = runComposeUiTest {
    showField(copiedText = " sample x12 ")

    onNode(hasSetTextAction()).performClick().performSemanticsAction(SemanticsActions.PasteText)
    waitUntil("the pasted text is in the field", timeoutMillis = 10_000) { password.isNotEmpty() }

    assertEquals(" sample x12 ", password)
  }

  private class ClipboardHolding(private val text: String, clipboard: Clipboard) : Clipboard by clipboard {
    override suspend fun getClipEntry() = ClipEntry(StringSelection(text))
  }

  private fun isMarkedObfuscated(isObfuscated: Boolean) =
    SemanticsMatcher.expectValue(SemanticsProperties.IsPasswordObfuscated, isObfuscated)

  private fun ComposeUiTest.textForScreenReaders() =
    onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

  private fun ComposeUiTest.showField(copiedText: String = "") = setContent {
    CompositionLocalProvider(LocalClipboard provides ClipboardHolding(copiedText, LocalClipboard.current)) {
      TabsTheme {
        PasswordField(
          initialPassword = password,
          onPasswordChange = {
            reported += it
            password = it
          },
          labels = PasswordFieldLabels.Password,
          enabled = true,
          imeAction = ImeAction.Done,
          onImeAction = { passwordsAtImeAction += password },
          support = support,
        )
      }
    }
  }
}
