package dev.marzahn.tabs.ui.backup

import androidx.lifecycle.SavedStateHandle
import dev.marzahn.tabs.ui.navigation.TabsNavigator
import dev.marzahn.tabs.ui.test.FakeClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
internal class BackupSaveHarness(private val dispatcher: CoroutineDispatcher) {
  val records = FakeRecords()
  val picker = FakeFilePicker()

  fun saver(files: FakeBackupFiles = FakeBackupFiles(), destination: FakeDestination = FakeDestination()) =
    BackupSaver(files, records, FakeDestinations(destination), dispatcher)

  fun form(
    saver: BackupSaver,
    navigator: TabsNavigator = TabsNavigator(),
    savedState: SavedStateHandle = SavedStateHandle(),
  ) = SaveBackupViewModel(
    clock = FakeClock(Instant.parse("2026-12-14T12:00:00Z")),
    timeZoneProvider = { TimeZone.UTC },
    filePicker = picker,
    saver = saver,
    navigator = navigator,
    savedState = savedState,
  )

  context(scope: TestScope)
  fun save(files: FakeBackupFiles, destination: FakeDestination): BackupSaver {
    val saver = saver(files, destination)
    saver.start(SaveBackupForm(choice = PasswordChoice.NoPassword), destination)
    scope.runCurrent()
    return saver
  }

  context(scope: TestScope)
  fun reopen(destination: FakeDestination): BackupSaver {
    val saver = saver(destination = destination)
    saver.recoverAfterStop()
    scope.runCurrent()
    return saver
  }
}
