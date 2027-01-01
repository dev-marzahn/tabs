package dev.marzahn.tabs.ui.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import dev.marzahn.tabs.logic.backup.BackupFiles
import dev.marzahn.tabs.logic.doses.TimeZoneProvider
import dev.marzahn.tabs.logic.model.Medication
import dev.marzahn.tabs.logic.model.MedicationForm
import dev.marzahn.tabs.ui.common.ScreenTitleFocus
import dev.marzahn.tabs.ui.navigation.BackSwipe
import dev.marzahn.tabs.ui.navigation.Home
import dev.marzahn.tabs.ui.navigation.RestoreBackup
import dev.marzahn.tabs.ui.navigation.ScreensOf
import dev.marzahn.tabs.ui.navigation.Settings
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.navigation.advanceToTheEnd
import dev.marzahn.tabs.ui.test.FakeClock
import dev.marzahn.tabs.ui.theme.TabsTheme
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.TimeZone
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.navigation3.koinEntryProvider
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class, KoinExperimentalAPI::class)
internal class TabsAroundARestore(private val dispatcher: CoroutineDispatcher) {
  private val restore = RestoreHarness()
  private val saving = BackupSaveHarness(dispatcher)
  private val navigator = TabsNavigator()
  private var process = Process(savedState = null)
  private var isRunning by mutableStateOf(true)
  val backStack = mutableStateListOf<NavKey>(Home, Settings).also(navigator::attach)
  val backSwipe = BackSwipe()
  val files = FakeRestoreFiles()

  suspend fun addMedication() =
    restore.medications.add(Medication(name = "Examplin", form = MedicationForm.Tablet, unit = "tablet"))

  fun pickBackup() {
    process.chooser.chooseIn(CoroutineScope(dispatcher))
    restore.picker.answerOpening(FileChoice.Chosen(restore.file))
    navigator.navigate(RestoreBackup)
  }

  fun pickWhereToSave() = saving.picker.answer(FileChoice.Chosen(FakeDestination()))

  context(ui: ComposeUiTest)
  fun stopAndReopen() {
    val savedState = process.savedStates.performSave()
    isRunning = false
    ui.advanceToTheEnd()
    process.viewModelStore.clear()
    process = Process(savedState)
    isRunning = true
    ui.advanceToTheEnd()
  }

  @Composable
  fun Screens() {
    if (isRunning) ScreensIn(process)
  }

  @Composable
  private fun ScreensIn(process: Process) = CompositionLocalProvider(
    LocalSaveableStateRegistry provides process.savedStates,
    LocalViewModelStoreOwner provides process,
  ) {
    KoinIsolatedContext(process.koin) {
      TabsTheme {
        val entries = rememberDecoratedNavEntries(
          backStack = backStack,
          entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
          ),
          entryProvider = koinEntryProvider(),
        )
        backSwipe.Provide { ScreensOf(navigator, entries) }
      }
    }
  }

  private inner class Process(savedState: Map<String, List<Any?>>?) : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    val savedStates = SaveableStateRegistry(savedState) { true }
    val chooser = RestoreFileChooser(restore.picker, navigator)
    val koin = koinApplication {
      modules(
        backupUiModule,
        module {
          single { navigator }
          single { ScreenTitleFocus() }
          single { chooser }
          single { saving.saver() }
          single { restore.medications }
          single<BackupFiles> { files }
          single<BackupFilePicker> { saving.picker }
          single<RestoredBackupNotices> { restore.notices }
          single<Clock> { FakeClock(Instant.parse("2026-12-14T12:00:00Z")) }
          single<TimeZoneProvider> { TimeZoneProvider { TimeZone.UTC } }
          navigation<Home> {}
          navigation<Settings> {}
        },
      )
    }
  }
}
