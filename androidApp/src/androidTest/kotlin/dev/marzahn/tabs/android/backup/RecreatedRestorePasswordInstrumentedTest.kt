package dev.marzahn.tabs.android.backup

import android.content.Context
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.marzahn.tabs.android.assertShownWithNoFieldFocusedAndNoKeyboard
import dev.marzahn.tabs.android.awaitNode
import dev.marzahn.tabs.android.click
import dev.marzahn.tabs.android.closeKeyboard
import dev.marzahn.tabs.android.openKeyboardIn
import dev.marzahn.tabs.android.openTodayByTouch
import dev.marzahn.tabs.android.text
import dev.marzahn.tabs.android.typeAndCloseKeyboard
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.ui.resources.Res
import dev.marzahn.tabs.ui.resources.backup_password
import dev.marzahn.tabs.ui.resources.backup_restore_open
import dev.marzahn.tabs.ui.resources.backup_restore_password_title
import dev.marzahn.tabs.ui.resources.backup_restore_password_wrong
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File

@RunWith(AndroidJUnit4::class)
class RecreatedRestorePasswordInstrumentedTest {
  @get:Rule
  val compose = createEmptyComposeRule()

  private val file = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "locked.tabsbackup")
  private val password = hasSetTextAction() and hasText(text(Res.string.backup_password))
  private val wrongPassword = hasText(text(Res.string.backup_restore_password_wrong))

  @Before
  fun saveABackupWithAPassword() = runBlocking {
    GlobalContext.get().get<BackupFiles>().create("examplin password") { file.outputStream() }
  }

  @After
  fun deleteTheBackup() {
    file.delete()
  }

  @Test
  fun aRefusedPasswordKeepsItsErrorAndOpensNoKeyboardOnceItWasClosed() = compose.openTodayByTouch { activity ->
    compose.pickBackupToRestore(file, titleOfFirstStep = Res.string.backup_restore_password_title)
    compose.typeAndCloseKeyboard(activity, password, "wrong")
    compose.click(hasText(text(Res.string.backup_restore_open)))
    compose.awaitNode(wrongPassword)
    compose.awaitNode(password and isFocused())
    compose.openKeyboardIn(activity, password)
    compose.closeKeyboard(activity)

    activity.recreate()

    compose.assertShownWithNoFieldFocusedAndNoKeyboard(activity, password and hasText("•••••"))
    compose.awaitNode(wrongPassword)
  }
}
