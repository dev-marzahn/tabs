package dev.marzahn.tabs.ui.home

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import dev.marzahn.tabs.logic.backup.PassedDoses
import dev.marzahn.tabs.logic.backup.RemindersAfterRestore
import dev.marzahn.tabs.logic.backup.ReminderReset
import dev.marzahn.tabs.logic.database.TabsDatabase
import dev.marzahn.tabs.logic.database.buildTabsDatabase
import dev.marzahn.tabs.logic.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val RESTORE_IN_AN_EMPTY_DATABASE = 0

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
    reminders.notice.first { it == RestoredRemindersNotice.NotSet }

    assertFalse(reminders.tryAgain())
    runCurrent()
    assertEquals(RestoredRemindersNotice.NotSet, reminders.notice.value)

    phone.canSetReminders = true
    assertTrue(reminders.tryAgain())
    runCurrent()
    assertEquals(RestoredRemindersNotice.SetByRetry, reminders.notice.value)
  }

  @Test
  fun theNoticeGoesOnceAnythingElseSetsTheReminders() = runTest(dispatcher) {
    phone.restoreWithUnsetReminders.value = RESTORE_IN_AN_EMPTY_DATABASE
    val reminders = restoredReminders()
    reminders.notice.first { it == RestoredRemindersNotice.NotSet }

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

    reminders.notice.first { it == RestoredRemindersNotice.NotSet }

    assertEquals(0, databaseOpening.failuresLeft)
  }

  @Test
  fun aNoticeSeenLateDoesNotCloseTheOneThatReplacedIt() = runTest(dispatcher) {
    phone.restoreWithUnsetReminders.value = RESTORE_IN_AN_EMPTY_DATABASE
    val reminders = restoredReminders()
    reminders.notice.first { it == RestoredRemindersNotice.NotSet }

    reminders.dismiss(RestoredRemindersNotice.SetByRetry)
    assertEquals(RestoredRemindersNotice.NotSet, reminders.notice.value)

    reminders.dismiss(RestoredRemindersNotice.NotSet)
    assertNull(reminders.notice.value)
  }

  private fun restoredReminders() = RestoredReminders(RemindersAfterRestore(phone, database), phone)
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

private class FakePhoneReminders: ReminderReset, ReminderScheduler {
  override val restoreWithUnsetReminders = MutableStateFlow<Int?>(null)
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
