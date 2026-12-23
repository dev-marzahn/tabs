package dev.marzahn.tabs.ui.home

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import dev.marzahn.tabs.logic.backup.DataInTabs
import dev.marzahn.tabs.logic.backup.PassedDoses
import dev.marzahn.tabs.logic.backup.RemindersAfterRestore
import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val RESTORE_IN_AN_EMPTY_DATABASE = 0
private const val RESTORE_THAT_NEVER_REACHED_THE_DATABASE = 1
private val restoredDataNotSet = RestoredRemindersNotice.NotSet(DataInTabs.Restored)

@OptIn(ExperimentalCoroutinesApi::class)
class RestoredRemindersTest {
  private val dispatcher = StandardTestDispatcher()
  private val databaseOpening = DatabaseOpening()
  private val database = buildTabsDatabase(
    Room.inMemoryDatabaseBuilder<TabsDatabase>().addCallback(databaseOpening),
  )
  private val phone = FakePhoneReminders()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
    database.close()
  }

  @Test
  fun remindersThatCannotBeSetAreToldUntilARetrySetsThem() = runTest(dispatcher) {
    phone.restoreWithUnsetReminders.value = RESTORE_IN_AN_EMPTY_DATABASE
    val reminders = restoredReminders()
    reminders.notice.first { it == restoredDataNotSet }

    assertFalse(reminders.tryAgain())
    runCurrent()
    assertEquals(restoredDataNotSet, reminders.notice.value)

    phone.canSetReminders = true
    assertTrue(reminders.tryAgain())
    runCurrent()
    assertEquals(RestoredRemindersNotice.SetByRetry, reminders.notice.value)
  }

  @Test
  fun aCutOffRestoreThatLeftTheOldDataIsToldUntilARetrySetsItsReminders() = runTest(dispatcher) {
    phone.restoreWithUnsetReminders.value = RESTORE_THAT_NEVER_REACHED_THE_DATABASE
    val reminders = restoredReminders()
    reminders.notice.first { it == RestoredRemindersNotice.NotSet(DataInTabs.FromBeforeTheRestore) }

    phone.canSetReminders = true
    assertTrue(reminders.tryAgain())
    runCurrent()
    assertEquals(RestoredRemindersNotice.SetByRetry, reminders.notice.value)
  }

  @Test
  fun aBackupIsOnlyToldAsRestoredOnceARetrySetsItsReminders() = runTest(dispatcher) {
    val reminders = remindersOfABackupPostedBeforeTheyAreKnownNotSet()
    assertIs<RestoredRemindersNotice.NotSet>(reminders.notice.value)

    assertFalse(reminders.tryAgain())
    runCurrent()
    assertIs<RestoredRemindersNotice.NotSet>(reminders.notice.value)

    phone.canSetReminders = true
    assertTrue(reminders.tryAgain())
    runCurrent()
    assertEquals(RestoredRemindersNotice.BackupRestored(3), reminders.notice.value)
  }

  @Test
  fun aBackupIsStillToldAsRestoredWhenAnythingElseSetsItsReminders() = runTest(dispatcher) {
    val reminders = remindersOfABackupPostedBeforeTheyAreKnownNotSet()

    phone.canSetReminders = true
    phone.reschedule()
    runCurrent()

    assertEquals(RestoredRemindersNotice.BackupRestored(3), reminders.notice.value)
  }

  @Test
  fun theNoticeGoesOnceAnythingElseSetsTheReminders() = runTest(dispatcher) {
    phone.restoreWithUnsetReminders.value = RESTORE_IN_AN_EMPTY_DATABASE
    val reminders = restoredReminders()
    reminders.notice.first { it == restoredDataNotSet }

    phone.canSetReminders = true
    phone.reschedule()
    runCurrent()

    assertNull(reminders.notice.value)
  }

  @Test
  fun aFailedReadDoesNotHideThatTheRemindersAreNotSet() = runTest(dispatcher) {
    databaseOpening.failuresLeft = 1
    phone.restoreWithUnsetReminders.value = RESTORE_IN_AN_EMPTY_DATABASE
    val reminders = restoredReminders()

    reminders.notice.first { it == restoredDataNotSet }

    assertEquals(0, databaseOpening.failuresLeft)
  }

  @Test
  fun aNoticeSeenLateDoesNotCloseTheOneThatReplacedIt() = runTest(dispatcher) {
    phone.restoreWithUnsetReminders.value = RESTORE_IN_AN_EMPTY_DATABASE
    val reminders = restoredReminders()
    reminders.notice.first { it == restoredDataNotSet }

    reminders.dismiss(RestoredRemindersNotice.SetByRetry)
    assertEquals(restoredDataNotSet, reminders.notice.value)

    reminders.dismiss(restoredDataNotSet)
    assertNull(reminders.notice.value)
  }

  private fun restoredReminders() = RestoredReminders(RemindersAfterRestore(phone, database), phone)

  private suspend fun remindersOfABackupPostedBeforeTheyAreKnownNotSet(): RestoredReminders {
    phone.restoreWithUnsetReminders.value = RESTORE_IN_AN_EMPTY_DATABASE
    return restoredReminders().also { reminders ->
      reminders.post(medicationCount = 3, remindersAreSet = false)
      phone.restoreWithUnsetReminders.lastDelivered.first { it == RESTORE_IN_AN_EMPTY_DATABASE }
    }
  }
}

private class DatabaseOpening : RoomDatabase.Callback() {
  var failuresLeft = 0

  override fun onOpen(connection: SQLiteConnection) {
    if (failuresLeft > 0) {
      failuresLeft--
      error("The database can't be read yet")
    }
  }
}

@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
private class DeliveryTrackingStateFlow<T>(
  initial: T,
  private val state: MutableStateFlow<T> = MutableStateFlow(initial),
) : MutableStateFlow<T> by state {
  val lastDelivered = MutableStateFlow<T?>(null)

  override suspend fun collect(collector: FlowCollector<T>): Nothing = state.collect { value ->
    collector.emit(value)
    lastDelivered.value = value
  }
}

private class FakePhoneReminders: ReminderReset, ReminderScheduler {
  override val restoreWithUnsetReminders = DeliveryTrackingStateFlow<Int?>(null)
  override val exactAlarmsAllowed = true
  var canSetReminders = false

  override suspend fun reschedule() {
    check(canSetReminders)
    restoreWithUnsetReminders.value = null
  }

  override suspend fun resetAfter(
    passedDoses: PassedDoses,
    replaceData: suspend (restoreId: Int) -> Unit,
  ): Boolean = error("Not restored here")
}
